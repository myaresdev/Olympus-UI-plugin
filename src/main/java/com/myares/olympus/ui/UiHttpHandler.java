package com.myares.olympus.ui;

import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.ChannelHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.SimpleChannelInboundHandler;
import io.netty.handler.codec.http.FullHttpRequest;
import io.netty.handler.codec.http.FullHttpResponse;
import io.netty.handler.codec.http.HttpHeaderNames;
import io.netty.handler.codec.http.HttpHeaderValues;
import io.netty.handler.codec.http.HttpMethod;
import io.netty.handler.codec.http.HttpResponseStatus;
import io.netty.handler.codec.http.HttpUtil;
import io.netty.handler.codec.http.QueryStringDecoder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/**
 * One handler for the whole site: the built UI, the game assets, user content (camera photos,
 * voice messages) and the setup API. Stateless, so a single instance serves every connection.
 */
@ChannelHandler.Sharable
final class UiHttpHandler extends SimpleChannelInboundHandler<FullHttpRequest> {
    private static final Logger LOGGER = LoggerFactory.getLogger(UiHttpHandler.class);

    static final String API_PREFIX = "/api/";
    static final String CONFIGURATION_PREFIX = "/configuration/";
    static final String ASSETS_PREFIX = DiscoveredDefaults.ASSETS_PATH + "/";
    static final String CAMERA_PREFIX = DiscoveredDefaults.USERCONTENT_PATH + "/camera/";
    static final String THUMBNAIL_PREFIX = CAMERA_PREFIX + "thumbnail/";
    static final String VOICE_PREFIX = DiscoveredDefaults.USERCONTENT_PATH + "/voice/";

    private static final String HTTP_DATE = "EEE, dd MMM yyyy HH:mm:ss zzz";
    private static final String API_ONLY_NOTICE = "Olympus UI plugin: setup API and client configuration only.\n"
            + "Open the client from your CMS; it fetches /configuration/renderer-config.json from here.\n";

    private final SetupApi setupApi;
    private volatile StaticFiles ui;
    private volatile StaticFiles assets;
    private volatile StaticFiles camera;
    private volatile StaticFiles thumbnails;
    private volatile StaticFiles voice;

    UiHttpHandler(SetupApi setupApi, UiSettings settings) {
        super(FullHttpRequest.class, true);
        this.setupApi = setupApi;
        reload(settings);
    }

    void reload(UiSettings settings) {
        ui = settings.uiDir == null ? null : new StaticFiles(settings.uiDir);
        assets = settings.assetsDir == null ? null : new StaticFiles(settings.assetsDir);
        camera = settings.cameraDir == null ? null : new StaticFiles(settings.cameraDir);
        thumbnails = settings.thumbnailDir == null ? null : new StaticFiles(settings.thumbnailDir);
        voice = settings.voiceDir == null ? null : new StaticFiles(settings.voiceDir);
        setupApi.reload(settings);
    }

    @Override
    protected void channelRead0(ChannelHandlerContext ctx, FullHttpRequest request) {
        FullHttpResponse response;
        try {
            response = route(ctx, request);
        } catch (RuntimeException e) {
            LOGGER.error("Olympus UI -> {} {} failed", request.method(), request.uri(), e);
            response = HttpResponses.error(HttpResponseStatus.INTERNAL_SERVER_ERROR, "internal_error");
        }

        HttpResponses.cors(response, request.headers().get(HttpHeaderNames.ORIGIN));
        if (request.method().equals(HttpMethod.HEAD)) {
            FullHttpResponse withBody = response;
            response = withBody.replace(Unpooled.EMPTY_BUFFER);
            withBody.release();
        }

        boolean keepAlive = HttpUtil.isKeepAlive(request);
        response.headers().set(HttpHeaderNames.CONNECTION, keepAlive ? HttpHeaderValues.KEEP_ALIVE : HttpHeaderValues.CLOSE);
        if (keepAlive) {
            ctx.writeAndFlush(response);
        } else {
            ctx.writeAndFlush(response).addListener(ChannelFutureListener.CLOSE);
        }
    }

    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
        if (!(cause instanceof IOException)) {
            LOGGER.warn("Olympus UI -> http connection dropped: {}", cause.toString());
        }
        ctx.close();
    }

    private FullHttpResponse route(ChannelHandlerContext ctx, FullHttpRequest request) {
        if (!request.decoderResult().isSuccess()) {
            return HttpResponses.error(HttpResponseStatus.BAD_REQUEST, "bad_request");
        }

        HttpMethod method = request.method();
        if (method.equals(HttpMethod.OPTIONS)) {
            return HttpResponses.empty(HttpResponseStatus.NO_CONTENT);
        }

        String path = new QueryStringDecoder(request.uri()).path();

        if (path.startsWith(API_PREFIX)) {
            return setupApi.handle(request, path, ctx.channel().remoteAddress());
        }

        if (!method.equals(HttpMethod.GET) && !method.equals(HttpMethod.HEAD)) {
            return HttpResponses.error(HttpResponseStatus.METHOD_NOT_ALLOWED, "method_not_allowed");
        }

        if (path.equals(CONFIGURATION_PREFIX + ConfigTemplates.RENDERER)) {
            return setupApi.configFile(request, ConfigTemplates.RENDERER);
        }
        if (path.equals(CONFIGURATION_PREFIX + ConfigTemplates.UI)) {
            return setupApi.configFile(request, ConfigTemplates.UI);
        }

        if (path.startsWith(ASSETS_PREFIX)) {
            return file(request, assets, path.substring(ASSETS_PREFIX.length() - 1), HttpResponses.STATIC_CACHE);
        }
        if (path.startsWith(THUMBNAIL_PREFIX)) {
            return file(request, thumbnails, path.substring(THUMBNAIL_PREFIX.length() - 1), HttpResponses.NO_STORE);
        }
        if (path.startsWith(CAMERA_PREFIX)) {
            return file(request, camera, path.substring(CAMERA_PREFIX.length() - 1), HttpResponses.STATIC_CACHE);
        }
        if (path.startsWith(VOICE_PREFIX)) {
            return file(request, voice, path.substring(VOICE_PREFIX.length() - 1), HttpResponses.STATIC_CACHE);
        }

        return site(request, path);
    }

    /* Everything without an extension is a client route: the SPA decides what to show. */
    private FullHttpResponse site(FullHttpRequest request, String path) {
        if (ui == null) {
            return path.equals("/") ? HttpResponses.bytes(HttpResponseStatus.OK, "text/plain; charset=utf-8", API_ONLY_NOTICE.getBytes(StandardCharsets.UTF_8), HttpResponses.NO_STORE) : HttpResponses.error(HttpResponseStatus.NOT_FOUND, "not_found");
        }
        File target = ui.resolve(path);
        if (target == null && !lastSegmentHasExtension(path)) {
            target = ui.resolve("/index.html");
        }
        if (target == null) {
            return HttpResponses.error(HttpResponseStatus.NOT_FOUND, "not_found");
        }

        boolean volatileFile = target.getName().equals("index.html") || path.startsWith(CONFIGURATION_PREFIX);
        return send(request, target, volatileFile ? HttpResponses.NO_STORE : HttpResponses.STATIC_CACHE);
    }

    private static FullHttpResponse file(FullHttpRequest request, StaticFiles files, String path, String cacheControl) {
        File target = files == null ? null : files.resolve(path);
        if (target == null) {
            return HttpResponses.error(HttpResponseStatus.NOT_FOUND, "not_found");
        }
        return send(request, target, cacheControl);
    }

    private static FullHttpResponse send(FullHttpRequest request, File target, String cacheControl) {
        long lastModified = target.lastModified() / 1000L * 1000L;
        if (notModifiedSince(request.headers().get(HttpHeaderNames.IF_MODIFIED_SINCE), lastModified)) {
            FullHttpResponse response = HttpResponses.empty(HttpResponseStatus.NOT_MODIFIED);
            response.headers().set(HttpHeaderNames.CACHE_CONTROL, cacheControl);
            return response;
        }

        try {
            FullHttpResponse response = HttpResponses.bytes(HttpResponseStatus.OK, StaticFiles.contentType(target.getName()), StaticFiles.read(target), cacheControl);
            response.headers().set(HttpHeaderNames.LAST_MODIFIED, httpDate().format(new Date(lastModified)));
            return response;
        } catch (IOException e) {
            LOGGER.error("Olympus UI -> cannot read {}", target, e);
            return HttpResponses.error(HttpResponseStatus.INTERNAL_SERVER_ERROR, "read_failed");
        }
    }

    static boolean lastSegmentHasExtension(String path) {
        int slash = path.lastIndexOf('/');
        return path.indexOf('.', slash + 1) >= 0;
    }

    private static boolean notModifiedSince(String header, long lastModified) {
        if (header == null || header.isEmpty() || lastModified <= 0) {
            return false;
        }
        try {
            return httpDate().parse(header.trim()).getTime() >= lastModified;
        } catch (ParseException e) {
            return false;
        }
    }

    private static SimpleDateFormat httpDate() {
        SimpleDateFormat format = new SimpleDateFormat(HTTP_DATE, Locale.US);
        format.setTimeZone(TimeZone.getTimeZone("GMT"));
        return format;
    }
}
