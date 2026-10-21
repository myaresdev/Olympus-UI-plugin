package com.myares.olympus.ui;

import com.google.gson.JsonObject;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.http.DefaultFullHttpResponse;
import io.netty.handler.codec.http.FullHttpResponse;
import io.netty.handler.codec.http.HttpHeaderNames;
import io.netty.handler.codec.http.HttpResponseStatus;
import io.netty.handler.codec.http.HttpUtil;
import io.netty.handler.codec.http.HttpVersion;

import java.nio.charset.StandardCharsets;

final class HttpResponses {
    static final String NO_STORE = "no-store";
    static final String STATIC_CACHE = "public, max-age=3600";

    private HttpResponses() {
    }

    static FullHttpResponse json(HttpResponseStatus status, JsonObject body) {
        return bytes(status, "application/json; charset=utf-8", SetupStore.toJson(body).getBytes(StandardCharsets.UTF_8), NO_STORE);
    }

    static FullHttpResponse ok(String key, boolean value) {
        JsonObject body = new JsonObject();
        body.addProperty(key, value);
        return json(HttpResponseStatus.OK, body);
    }

    static FullHttpResponse error(HttpResponseStatus status, String code) {
        JsonObject body = new JsonObject();
        body.addProperty("ok", false);
        body.addProperty("error", code);
        return json(status, body);
    }

    static FullHttpResponse empty(HttpResponseStatus status) {
        FullHttpResponse response = new DefaultFullHttpResponse(HttpVersion.HTTP_1_1, status, Unpooled.EMPTY_BUFFER);
        HttpUtil.setContentLength(response, 0);
        return response;
    }

    static FullHttpResponse bytes(HttpResponseStatus status, String contentType, byte[] body, String cacheControl) {
        FullHttpResponse response = new DefaultFullHttpResponse(HttpVersion.HTTP_1_1, status, Unpooled.wrappedBuffer(body));
        response.headers().set(HttpHeaderNames.CONTENT_TYPE, contentType);
        response.headers().set(HttpHeaderNames.CACHE_CONTROL, cacheControl);
        HttpUtil.setContentLength(response, body.length);
        return response;
    }

    /** The client is served by the web server, so every page origin may read the config and call the setup API. */
    static FullHttpResponse cors(FullHttpResponse response, String origin) {
        if (origin != null && !origin.isEmpty()) {
            response.headers().set(HttpHeaderNames.ACCESS_CONTROL_ALLOW_ORIGIN, origin);
            response.headers().set(HttpHeaderNames.ACCESS_CONTROL_ALLOW_HEADERS, "Content-Type, " + SetupAuthorization.TOKEN_HEADER);
            response.headers().set(HttpHeaderNames.ACCESS_CONTROL_ALLOW_METHODS, "GET, POST, OPTIONS");
            response.headers().set(HttpHeaderNames.VARY, "Origin");
        }
        return response;
    }
}
