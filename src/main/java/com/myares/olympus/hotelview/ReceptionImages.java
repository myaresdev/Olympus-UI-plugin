package com.myares.olympus.hotelview;

import com.myares.olympus.badges.BadgeAdmin;
import com.myares.olympus.custombadges.CustomBadgeException;
import com.myares.olympus.ui.AssetsFolder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * The hotel view artwork folder ({@code images/reception} below the game assets) for the scene
 * editor (9418-9419 in, 9418-9419 out): its file list and the uploads from the staff's browser.
 * The staff of a hosted hotel has no file access to the server and a web server does not list a
 * static folder, so both go through the game socket. An image is larger than a game packet: it
 * arrives in chunks, each acknowledged before the client sends the next.
 */
public final class ReceptionImages {
    private static final Logger LOGGER = LoggerFactory.getLogger(ReceptionImages.class);

    public static final int REQUEST_LIST = 9418;
    public static final int UPLOAD = 9419;
    public static final int LIST = 9418;
    public static final int RESULT = 9419;

    public static final String PATH = "images/reception";
    public static final int MAX_BYTES = 4 * 1024 * 1024;

    static final int MAX_LISTED = 500;
    static final int MAX_DIMENSION = 8192;
    static final long UPLOAD_TTL_MS = 120_000L;

    private static final Pattern IMAGE_FILE = Pattern.compile(".+\\.(png|gif|webp|jpe?g)$", Pattern.CASE_INSENSITIVE);
    /* The name becomes a URL below the web root: one plain file name with an image extension, nothing else. */
    private static final Pattern UPLOAD_NAME = Pattern.compile("^[A-Za-z0-9][A-Za-z0-9_-]{0,47}\\.(png|gif|webp|jpe?g)$", Pattern.CASE_INSENSITIVE);

    static final class Upload {
        final String name;
        final byte[] data;
        final long startedAt;
        int received;

        Upload(String name, int total, long startedAt) {
            this.name = name;
            this.data = new byte[total];
            this.startedAt = startedAt;
        }
    }

    private static final Map<Integer, Upload> UPLOADS = new ConcurrentHashMap<>();

    private ReceptionImages() {
    }

    /** The folder on this machine, or an empty string when the hotel's assets folder is not set. */
    public static String folder() {
        String assets = AssetsFolder.current();
        return assets == null ? "" : new File(assets, PATH).getAbsolutePath().replace('\\', '/');
    }

    public static boolean isReadable(String folder) {
        if (folder == null || folder.isEmpty()) return false;

        try {
            return Files.isDirectory(Paths.get(folder));
        } catch (InvalidPathException e) {
            return false;
        }
    }

    public static boolean isWritable(String folder) {
        return BadgeAdmin.isUsableDirectory(folder);
    }

    public static boolean isValidUploadName(String name) {
        return name != null && UPLOAD_NAME.matcher(name).matches();
    }

    public static List<String> list(String folder) {
        if (!isReadable(folder)) return Collections.emptyList();

        List<String> names = new ArrayList<>();

        try (DirectoryStream<Path> stream = Files.newDirectoryStream(Paths.get(folder))) {
            for (Path file : stream) {
                String name = file.getFileName().toString();
                if (IMAGE_FILE.matcher(name).matches() && Files.isRegularFile(file)) names.add(name);
            }
        } catch (IOException e) {
            LOGGER.error("Olympus UI -> could not list the hotel view artwork in {}", folder, e);
            return Collections.emptyList();
        }

        names.sort(String.CASE_INSENSITIVE_ORDER.thenComparing(String::compareTo));
        return names.size() > MAX_LISTED ? new ArrayList<>(names.subList(0, MAX_LISTED)) : names;
    }

    /** One chunk of an upload. Returns the bytes received so far: {@code total} once the file is in the folder. */
    public static int receive(int userId, String name, int total, int offset, byte[] chunk) throws CustomBadgeException {
        int received = receive(folder(), UPLOADS, userId, name, total, offset, chunk, System.currentTimeMillis());

        if (received == total) LOGGER.info("Olympus UI -> hotel view image {} uploaded by user {}", name, userId);
        return received;
    }

    static int receive(String folder, Map<Integer, Upload> uploads, int userId, String name, int total, int offset, byte[] chunk, long now)
            throws CustomBadgeException {
        try {
            return accept(folder, uploads, userId, name, total, offset, chunk, now);
        } catch (CustomBadgeException e) {
            // A refused chunk ends the upload: the client starts over from the first byte.
            uploads.remove(userId);
            throw e;
        }
    }

    private static int accept(String folder, Map<Integer, Upload> uploads, int userId, String name, int total, int offset, byte[] chunk, long now)
            throws CustomBadgeException {
        if (!isWritable(folder)) {
            throw new CustomBadgeException("not_configured", "The assets folder is not set or its " + PATH + " folder is not writable on this host.");
        }
        if (!isValidUploadName(name)) {
            throw new CustomBadgeException("invalid_name", "An image name takes letters, digits, hyphens and underscores, and ends in .png, .gif, .webp or .jpg.");
        }
        if (total > MAX_BYTES) {
            throw new CustomBadgeException("too_large", "The image exceeds " + (MAX_BYTES / (1024 * 1024)) + " MB.");
        }
        if (total <= 0 || chunk == null || chunk.length == 0 || offset < 0 || chunk.length > total - offset) {
            throw new CustomBadgeException("invalid_image", "The image is empty or arrived incomplete.");
        }

        // An upload dropped half way (closed tab, lost connection) would keep its buffer until the next restart.
        uploads.values().removeIf(pending -> now - pending.startedAt > UPLOAD_TTL_MS);

        Upload upload;

        if (offset == 0) {
            if (isTaken(folder, name)) {
                throw new CustomBadgeException("name_taken", "An image with this name is already in the folder.");
            }

            upload = new Upload(name, total, now);
            uploads.put(userId, upload);
        } else {
            upload = uploads.get(userId);

            if (upload == null || !upload.name.equals(name) || upload.data.length != total || upload.received != offset) {
                throw new CustomBadgeException("upload_interrupted", "The upload was interrupted.");
            }
        }

        System.arraycopy(chunk, 0, upload.data, offset, chunk.length);
        upload.received = offset + chunk.length;

        if (upload.received < total) return upload.received;

        uploads.remove(userId);
        store(folder, name, upload.data);
        return total;
    }

    /* Case-insensitive like the folder of a Windows host: two names one capital apart would be one file there. */
    static boolean isTaken(String folder, String name) {
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(Paths.get(folder))) {
            for (Path file : stream) {
                if (file.getFileName().toString().equalsIgnoreCase(name)) return true;
            }
        } catch (IOException e) {
            LOGGER.error("Olympus UI -> could not read the hotel view artwork folder {}", folder, e);
        }

        return false;
    }

    static void store(String folder, String name, byte[] data) throws CustomBadgeException {
        checkContent(name, data);

        Path target = Paths.get(folder).resolve(name);

        try {
            Files.write(target, data, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        } catch (FileAlreadyExistsException e) {
            throw new CustomBadgeException("name_taken", "An image with this name is already in the folder.");
        } catch (IOException e) {
            LOGGER.error("Olympus UI -> could not write the hotel view image {} into {}", name, folder, e);

            try {
                Files.deleteIfExists(target);
            } catch (IOException ignored) {
                // The half-written file stays; the write failure above is what the staff needs to see.
            }

            throw new CustomBadgeException("write_failed", "The image could not be written.");
        }
    }

    /** The bytes must be the image the extension announces: the file is served as it is from the web root. */
    static void checkContent(String name, byte[] data) throws CustomBadgeException {
        String extension = name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        String format = "jpg".equals(extension) ? "jpeg" : extension;

        if (!format.equals(signature(data))) {
            throw new CustomBadgeException("invalid_image", "The file is not a ." + extension + " image.");
        }

        // The JDK has no WebP reader: its signature is all that can be checked.
        if ("webp".equals(format)) return;

        int width;
        int height;

        // Header only: decoding the pixels of a crafted image could take hundreds of megabytes.
        try (ImageInputStream input = new MemoryCacheImageInputStream(new ByteArrayInputStream(data))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) throw new CustomBadgeException("invalid_image", "The image could not be read.");

            ImageReader reader = readers.next();

            try {
                reader.setInput(input, true, true);
                width = reader.getWidth(0);
                height = reader.getHeight(0);
            } finally {
                reader.dispose();
            }
        } catch (IOException | RuntimeException e) {
            throw new CustomBadgeException("invalid_image", "The image could not be read.");
        }

        if (width <= 0 || height <= 0 || width > MAX_DIMENSION || height > MAX_DIMENSION) {
            throw new CustomBadgeException("wrong_dimensions", "The image is larger than " + MAX_DIMENSION + " pixels on one side.");
        }
    }

    static String signature(byte[] data) {
        if (startsWith(data, 0, 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A)) return "png";
        if (startsWith(data, 0, 'G', 'I', 'F', '8') && data.length > 5 && (data[4] == '7' || data[4] == '9') && data[5] == 'a') return "gif";
        if (startsWith(data, 0, 0xFF, 0xD8, 0xFF)) return "jpeg";
        if (startsWith(data, 0, 'R', 'I', 'F', 'F') && startsWith(data, 8, 'W', 'E', 'B', 'P')) return "webp";
        return "";
    }

    private static boolean startsWith(byte[] data, int offset, int... expected) {
        if (data.length < offset + expected.length) return false;

        for (int i = 0; i < expected.length; i++) {
            if ((data[offset + i] & 0xFF) != expected[i]) return false;
        }

        return true;
    }
}
