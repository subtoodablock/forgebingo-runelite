package com.forgebingo.core;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;
import java.io.IOException;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import okhttp3.HttpUrl;
import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * The only class that knows the HTTP routes. Blocking: call from the plugin's
 * executor, never the client or EDT thread. Every request carries the key in
 * {@code X-API-Key} (plus {@code Accept}, {@code X-Plugin-Version} and {@code X-Plugin-Decimals}; JSON bodies are {@code Content-Type: application/json}) and only ever goes to the configured base URL.
 */
public final class ApiClient
{
    private static final MediaType JSON = MediaType.parse("application/json; charset=utf-8");
    private static final long MAX_BODY_BYTES = 2L * 1024 * 1024;
    private static final long MAX_ICON_BYTES = 1024L * 1024;
    public static final int MAX_SCREENSHOT_BYTES = 8 * 1024 * 1024;

    private final OkHttpClient http;
    /** same client with longer timeouts, for screenshot uploads only (a slow upload used to time out) */
    private final OkHttpClient uploadHttp;
    private final Gson gson;
    private final Supplier<String> baseUrl;
    private final Supplier<String> apiKey;
    private final String pluginVersion;

    // --- the direct door (2.1.13) ---
    // The frequent calls (board list, board, kills and drops, hello, time logged in) go to the same ForgeBingo server
    // through its database API (one function, plugin_rpc) instead of its plugin-api function. Same server, same key in
    // X-API-Key, same data, same answers. Only the ForgeBingo server has this door; any other address, and any answer
    // that says the door is missing, uses the plugin-api function as before. Pictures always use the function.
    static final String DIRECT_HOST = "bkdhejyrltialyqjjnko.supabase.co";
    /** the server's public ("publishable") key, the same one its website sends from every browser; not a secret */
    static final String DIRECT_KEY = "sb_publishable_CMCVaWzMnhuXzL4nmSld1g_OSTV0g_K";
    private static final long DIRECT_OFF_MILLIS = 10 * 60_000L;
    /** base URL -> address of the direct door, or null when that server has none */
    private final Function<HttpUrl, HttpUrl> directFor;
    private volatile long directOffUntil;
    /** the last full board list from the direct door, and the key it was for */
    private volatile ApiModels.BoardsResponse lastBoards;
    private volatile String lastBoardsFor;

    public ApiClient(OkHttpClient http, Gson gson, Supplier<String> baseUrl, Supplier<String> apiKey, String pluginVersion)
    {
        this(http, gson, baseUrl, apiKey, pluginVersion, ApiClient::defaultDirect);
    }

    /** The direct door of the ForgeBingo server itself; no other server has one. */
    static HttpUrl defaultDirect(HttpUrl base)
    {
        if (base == null || !base.isHttps() || !DIRECT_HOST.equals(base.host())) return null;
        return HttpUrl.parse("https://" + DIRECT_HOST + "/rest/v1/rpc/plugin_rpc");
    }

    ApiClient(OkHttpClient http, Gson gson, Supplier<String> baseUrl, Supplier<String> apiKey, String pluginVersion,
        Function<HttpUrl, HttpUrl> directFor)
    {
        this.directFor = directFor;
        // no redirects: OkHttp keeps custom headers (X-API-Key) on a redirect to another host, so a redirecting
        // server or proxy could collect the key
        this.http = http.newBuilder().followRedirects(false).followSslRedirects(false).build();
        this.uploadHttp = this.http.newBuilder().writeTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(60, java.util.concurrent.TimeUnit.SECONDS).callTimeout(90, java.util.concurrent.TimeUnit.SECONDS).build();
        this.gson = gson;
        this.baseUrl = baseUrl;
        this.apiKey = apiKey;
        this.pluginVersion = pluginVersion;
    }

    /** Validates a user-supplied base URL: https only (http allowed for localhost dev). */
    public static HttpUrl parseBaseUrl(String raw)
    {
        if (raw == null)
        {
            return null;
        }
        HttpUrl url = HttpUrl.parse(raw.trim());
        if (url == null)
        {
            return null;
        }
        boolean local = "localhost".equals(url.host()) || "127.0.0.1".equals(url.host());
        if (!url.isHttps() && !(local && "http".equals(url.scheme())))
        {
            return null;
        }
        return url;
    }

    /** The default base URL is a placeholder; it must be replaced before anything is sent. */
    public static boolean isPlaceholder(String raw)
    {
        return raw == null || raw.contains("YOUR-PROJECT-REF") || raw.contains("<");
    }

    public boolean configured()
    {
        String base = baseUrl.get();
        return !isPlaceholder(base) && parseBaseUrl(base) != null && !apiKey.get().trim().isEmpty();
    }

    // --- routes (single place; keep in sync with docs/API.md section 8) ---

    /** GET /v1/me */
    public ApiResult<ApiModels.Me> me()
    {
        return direct("me", null, ApiModels.Me.class, () -> get(url("v1", "me"), ApiModels.Me.class));
    }

    /**
     * POST /v1/hello: reports the logged-in RSN + account hash. The server binds each membership to that OSRS account
     * and says per event whether the name matches the one the player joined with.
     */
    public ApiResult<ApiModels.HelloResponse> hello(String rsn, String accountHash)
    {
        String name = Sanitizer.normalizeRsn(rsn);
        if (!Sanitizer.validRsn(name) || accountHash == null || !accountHash.matches("^-?[0-9]{1,20}$"))
        {
            return new ApiResult<>(400, null, "not logged in", "invalid_rsn", null, 0);
        }
        RequestBody body = RequestBody.create(JSON, gson.toJson(new ApiModels.HelloRequest(name, accountHash)));
        return direct("hello", gson.toJsonTree(new ApiModels.HelloRequest(name, accountHash)).getAsJsonObject(), ApiModels.HelloResponse.class,
            () -> execute(builder(url("v1", "hello")).post(body).build(), ApiModels.HelloResponse.class));
    }

    /**
     * POST /v1/playtime {rsn, accountHash}: says this game account is still logged in. The server adds the time since
     * the last such message to the account's hours for the stats page. A 404 means the server does not count it yet.
     */
    public ApiResult<Object> playtime(String rsn, String accountHash)
    {
        String name = Sanitizer.normalizeRsn(rsn);
        if (!Sanitizer.validRsn(name) || accountHash == null || !accountHash.matches("^-?[0-9]{1,20}$"))
        {
            return new ApiResult<>(400, null, "not logged in", "invalid_rsn", null, 0);
        }
        RequestBody body = RequestBody.create(JSON, gson.toJson(new ApiModels.HelloRequest(name, accountHash)));
        return direct("playtime", gson.toJsonTree(new ApiModels.HelloRequest(name, accountHash)).getAsJsonObject(), Object.class,
            () -> execute(builder(url("v1", "playtime")).post(body).build(), Object.class));
    }

    /**
     * POST /v1/wom/update {rsn}: asks the server to refresh this player's Wise Old Man stats for the bingos that track
     * them (sent on logout / world hop). The server rate-limits it; a 404 means this server has no WOM connector yet.
     */
    public ApiResult<ApiModels.WomUpdateResponse> womUpdate(String rsn)
    {
        String name = Sanitizer.normalizeRsn(rsn);
        if (!Sanitizer.validRsn(name)) return new ApiResult<>(400, null, "not logged in", "invalid_rsn", null, 0);
        RequestBody body = RequestBody.create(JSON, gson.toJson(java.util.Collections.singletonMap("rsn", name)));
        JsonObject args = new JsonObject();
        args.addProperty("rsn", name);
        return direct("wom-update", args, ApiModels.WomUpdateResponse.class,
            () -> execute(builder(url("v1", "wom", "update")).post(body).build(), ApiModels.WomUpdateResponse.class));
    }

    /** GET /v1/boards: non-draft events the user plays in. Poll no faster than every 5 s. */
    public ApiResult<ApiModels.BoardsResponse> boards()
    {
        String key = apiKey.get().trim();
        ApiModels.BoardsResponse have = key.equals(lastBoardsFor) ? lastBoards : null;
        ApiResult<ApiModels.BoardsResponse> r = boards(have == null ? null : have.etag);
        if (r.ok() && r.body != null && r.body.same && have == null)
        {
            // "same as yours", but there is none here (the key changed meanwhile): ask for the whole list
            r = boards(null);
        }
        if (!r.ok() || r.body == null) return r;
        if (r.body.same)
        {
            if (have == null) return new ApiResult<>(0, null, "unreadable response", null, null, 0);
            // a copy of the list, so nothing that reads one answer can change the next
            ApiModels.BoardsResponse copy = new ApiModels.BoardsResponse();
            copy.boards = new java.util.ArrayList<>(have.boards);
            copy.etag = have.etag;
            return new ApiResult<>(200, copy, null, null, null, 0);
        }
        if (r.body.etag != null && r.body.boards != null)
        {
            ApiModels.BoardsResponse keep = new ApiModels.BoardsResponse();
            keep.boards = new java.util.ArrayList<>(r.body.boards);
            keep.etag = r.body.etag;
            lastBoards = keep;
            lastBoardsFor = key;
        }
        return r;
    }

    private ApiResult<ApiModels.BoardsResponse> boards(String etag)
    {
        JsonObject args = new JsonObject();
        if (etag != null) args.addProperty("etag", etag);
        return direct("boards", args, ApiModels.BoardsResponse.class, () -> get(url("v1", "boards"), ApiModels.BoardsResponse.class));
    }

    /** GET /v1/boards/{teamBoardId} */
    public ApiResult<ApiModels.BoardResponse> board(String teamBoardId)
    {
        JsonObject args = new JsonObject();
        args.addProperty("teamBoardId", teamBoardId);
        return direct("board", args, ApiModels.BoardResponse.class, () -> get(url("v1", "boards", teamBoardId), ApiModels.BoardResponse.class));
    }

    /** POST /v1/boards/{teamBoardId}/working-on: mark or unmark a tile you are going for (your team sees it). */
    public ApiResult<Object> setWorkingOn(String teamBoardId, String tileId, boolean on)
    {
        java.util.Map<String, Object> m = new java.util.LinkedHashMap<>();
        m.put("tileId", tileId);
        m.put("on", on);
        RequestBody body = RequestBody.create(JSON, gson.toJson(m));
        JsonObject args = new JsonObject();
        args.addProperty("teamBoardId", teamBoardId);
        args.addProperty("tileId", tileId);
        args.addProperty("on", on);
        return direct("working-on", args, Object.class,
            () -> execute(builder(url("v1", "boards", teamBoardId, "working-on")).post(body).build(), Object.class));
    }

    /** GET /v1/boards/{teamBoardId}/leaderboard */
    public ApiResult<ApiModels.LeaderboardResponse> leaderboard(String teamBoardId)
    {
        JsonObject args = new JsonObject();
        args.addProperty("teamBoardId", teamBoardId);
        return direct("leaderboard", args, ApiModels.LeaderboardResponse.class,
            () -> get(url("v1", "boards", teamBoardId, "leaderboard"), ApiModels.LeaderboardResponse.class));
    }

    /** GET /v1/catalogue/items: id/name of the server's item catalogue (to resolve collection log names). */
    public ApiResult<ApiModels.CatalogueResponse> catalogueItems()
    {
        return get(url("v1", "catalogue", "items"), ApiModels.CatalogueResponse.class);
    }

    /**
     * POST /v1/game-events. The server fans the event out to every open event the player is in.
     * The eventId in the body is the idempotency key, so retries are safe.
     */
    public ApiResult<ApiModels.EventResult> sendEvent(GameEvent event)
    {
        event.pluginVersion = pluginVersion;
        Sanitizer.event(event);
        String json = gson.toJson(event);
        if (json.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > Sanitizer.MAX_EVENT_JSON_BYTES)
        {
            return new ApiResult<>(413, null, "event payload too large", "payload_too_large", null, 0);
        }
        RequestBody body = RequestBody.create(JSON, json);
        JsonObject args = new JsonObject();
        args.add("event", gson.toJsonTree(event));
        // the event's id makes a second send harmless, so falling back to the function after a failed try is safe
        return direct("game-event", args, ApiModels.EventResult.class,
            () -> execute(builder(url("v1", "game-events")).post(body).build(), ApiModels.EventResult.class));
    }

    /**
     * POST /v1/boards/{teamBoardId}/proofs (multipart). Attaches the screenshot to the given submissions
     * (from {@code matched[].submissionId}); 1-25 targets.
     */
    public ApiResult<ApiModels.ProofResponse> uploadProof(String teamBoardId, byte[] png, List<String> submissionIds)
    {
        return uploadProof(teamBoardId, png, submissionIds, null, null);
    }

    /** As above, also telling the server which keyword was stamped on the shot and when it was taken (ISO instant). */
    public ApiResult<ApiModels.ProofResponse> uploadProof(String teamBoardId, byte[] png, List<String> submissionIds, String stampKeyword, String capturedAt)
    {
        return uploadProof(teamBoardId, png, submissionIds, stampKeyword, capturedAt, null);
    }

    /** As above; label names the stored file after the task it proves ("Big boners" becomes big-boners_....png). */
    public ApiResult<ApiModels.ProofResponse> uploadProof(String teamBoardId, byte[] png, List<String> submissionIds, String stampKeyword, String capturedAt, String label)
    {
        if (png.length > MAX_SCREENSHOT_BYTES)
        {
            return new ApiResult<>(413, null, "screenshot too large", "payload_too_large", null, 0);
        }
        if (submissionIds.isEmpty() || submissionIds.size() > 25)
        {
            return new ApiResult<>(400, null, "1-25 submission ids required", "invalid_targets", null, 0);
        }
        RequestBody body = proofBody("submissionIds", String.join(",", submissionIds), png, stampKeyword, capturedAt, label);
        return withPreview(execute(uploadHttp, builder(url("v1", "boards", teamBoardId, "proofs")).post(body).build(), ApiModels.ProofResponse.class), png);
    }

    /**
     * The multipart body of a proof upload: what the picture is for (targetField: "submissionIds" or "taskId"), the
     * file name label, the stamped keyword and capture time (each at most 40 characters), then the picture itself.
     */
    private static RequestBody proofBody(String targetField, String target, byte[] png, String stampKeyword, String capturedAt, String label)
    {
        MultipartBody.Builder mb = new MultipartBody.Builder().setType(MultipartBody.FORM).addFormDataPart(targetField, target);
        addLabel(mb, label);
        if (stampKeyword != null && !stampKeyword.isEmpty()) mb.addFormDataPart("stampKeyword", stampKeyword.length() > 40 ? stampKeyword.substring(0, 40) : stampKeyword);
        if (capturedAt != null && !capturedAt.isEmpty()) mb.addFormDataPart("capturedAt", capturedAt.length() > 40 ? capturedAt.substring(0, 40) : capturedAt);
        return mb.addFormDataPart("file", fileName(png), RequestBody.create(MediaType.parse(mime(png)), png)).build();
    }

    private static String fileName(byte[] b) { return ScreenshotEncode.isJpeg(b) ? "proof.jpg" : "proof.png"; }
    private static String mime(byte[] b) { return ScreenshotEncode.isJpeg(b) ? "image/jpeg" : "image/png"; }

    /** POST /v1/boards/{team}/proofs with a taskId: a new pending submission for that task with this screenshot. */
    public ApiResult<ApiModels.ProofResponse> uploadTaskScreenshot(String teamBoardId, String taskId, byte[] png, String stampKeyword, String capturedAt, String label)
    {
        if (png.length > MAX_SCREENSHOT_BYTES)
        {
            return new ApiResult<>(413, null, "screenshot too large", "payload_too_large", null, 0);
        }
        RequestBody body = proofBody("taskId", taskId, png, stampKeyword, capturedAt, label);
        return withPreview(execute(uploadHttp, builder(url("v1", "boards", teamBoardId, "proofs")).post(body).build(), ApiModels.ProofResponse.class), png);
    }

    /**
     * After a screenshot was stored: sends a small copy of it (2.1.14) so lists on the website can show that instead of
     * downloading the full picture. It goes to the proof-thumb function that sits next to plugin-api on the same
     * server, with the same key. Whatever happens here, the upload's own answer is returned unchanged: the proof is
     * already saved, a preview is only a saving.
     */
    private ApiResult<ApiModels.ProofResponse> withPreview(ApiResult<ApiModels.ProofResponse> stored, byte[] picture)
    {
        try
        {
            String path = stored.ok() && stored.body != null && stored.body.proof != null ? stored.body.proof.storagePath : null;
            HttpUrl target = previewUrl(parseBaseUrl(baseUrl.get()));
            if (path == null || path.length() > 400 || target == null) return stored;
            byte[] small = ScreenshotEncode.preview(picture);
            if (small == null) return stored;
            RequestBody body = new MultipartBody.Builder().setType(MultipartBody.FORM)
                .addFormDataPart("path", path)
                .addFormDataPart("thumb", "thumb.jpg", RequestBody.create(MediaType.parse("image/jpeg"), small)).build();
            execute(uploadHttp, builder(target).post(body).build(), Void.class);
        }
        catch (RuntimeException ex)
        {
            // no preview: the site shows the full picture
        }
        return stored;
    }

    /** .../functions/v1/plugin-api becomes .../functions/v1/proof-thumb; any other address has no preview function. */
    static HttpUrl previewUrl(HttpUrl base)
    {
        if (base == null) return null;
        List<String> segs = new java.util.ArrayList<>(base.pathSegments());
        while (!segs.isEmpty() && segs.get(segs.size() - 1).isEmpty()) segs.remove(segs.size() - 1);
        if (segs.isEmpty() || !"plugin-api".equals(segs.get(segs.size() - 1))) return null;
        segs.set(segs.size() - 1, "proof-thumb");
        HttpUrl.Builder b = base.newBuilder().encodedPath("/");
        for (String s : segs) b.addPathSegment(s);
        return b.build();
    }

    /** The task name the server uses for the file name (letters, digits and spaces only, at most 60). */
    private static void addLabel(MultipartBody.Builder mb, String label)
    {
        if (label == null) return;
        String clean = label.replaceAll("[^A-Za-z0-9 ]", " ").trim().replaceAll("\\s+", " ");
        if (clean.isEmpty()) return;
        mb.addFormDataPart("label", clean.length() > 60 ? clean.substring(0, 60) : clean);
    }

    /** Fetches an icon from the server's icon proxy. Returns null on any failure. */
    public byte[] icon(String proxyPath)
    {
        if (!IconRef.isProxyPath(proxyPath))
        {
            return null;
        }
        HttpUrl base = parseBaseUrl(baseUrl.get());
        if (base == null)
        {
            return null;
        }
        HttpUrl.Builder b = base.newBuilder();
        for (String seg : proxyPath.substring(1).split("/"))
        {
            b.addPathSegment(seg);
        }
        try (Response r = http.newCall(builder(b.build()).get().build()).execute())
        {
            ResponseBody rb = r.body();
            if (!r.isSuccessful() || rb == null || rb.contentLength() > MAX_ICON_BYTES)
            {
                return null;
            }
            // never buffer more than the limit, whatever Content-Length says (it is absent on chunked replies)
            okio.BufferedSource source = rb.source();
            source.request(MAX_ICON_BYTES + 1);
            if (source.getBuffer().size() > MAX_ICON_BYTES)
            {
                return null;
            }
            return source.readByteArray();
        }
        catch (IOException ex)
        {
            return null;
        }
    }

    // --- plumbing ---

    /**
     * One call through the direct door, or through the plugin-api function when this server has no such door, when the
     * door is not there (404) or refuses the plugin (401, 403: then it is left alone for ten minutes), or when it is in
     * trouble (5xx). A call that never got an answer is not tried twice.
     */
    private <T> ApiResult<T> direct(String route, JsonObject args, Class<T> type, Supplier<ApiResult<T>> viaFunction)
    {
        HttpUrl target = System.currentTimeMillis() < directOffUntil ? null : directFor.apply(parseBaseUrl(baseUrl.get()));
        if (target == null) return viaFunction.get();
        JsonObject call = new JsonObject();
        call.addProperty("p_route", route);
        call.add("p_args", args == null ? new JsonObject() : args);
        Request request = builder(target).header("apikey", DIRECT_KEY).post(RequestBody.create(JSON, gson.toJson(call))).build();
        ApiResult<ApiModels.DirectAnswer> r = execute(http, request, ApiModels.DirectAnswer.class);
        if (r.status == 0) return new ApiResult<>(0, null, r.error, null, null, 0);
        ApiModels.DirectAnswer a = r.body;
        if (!r.ok() || a == null || a.status < 200)
        {
            if (r.status == 404 || r.status == 401 || r.status == 403) directOffUntil = System.currentTimeMillis() + DIRECT_OFF_MILLIS;
            return viaFunction.get();
        }
        if (a.status >= 300)
        {
            return new ApiResult<>(a.status, null, clip(a.message), clip(a.error), null, Math.max(0, a.retryAfter) * 1000L);
        }
        T parsed = null;
        if (type != Void.class && a.body != null && !a.body.isJsonNull())
        {
            try
            {
                parsed = sanitize(gson.fromJson(a.body, type));
            }
            catch (JsonSyntaxException ex)
            {
                return viaFunction.get();
            }
        }
        return new ApiResult<>(a.status, parsed, null, null, null, 0);
    }

    private HttpUrl url(String... segments)
    {
        HttpUrl base = parseBaseUrl(baseUrl.get());
        if (base == null)
        {
            throw new IllegalStateException("API base URL is not a valid https URL");
        }
        HttpUrl.Builder b = base.newBuilder();
        for (String s : segments)
        {
            if (s == null || s.isEmpty() || ".".equals(s) || "..".equals(s))
            {
                throw new IllegalArgumentException("bad path segment");
            }
            b.addPathSegment(s);
        }
        return b.build();
    }

    private Request.Builder builder(HttpUrl url)
    {
        return new Request.Builder().url(url)
            .header("X-API-Key", apiKey.get().trim())
            .header("Accept", "application/json")
            .header("X-Plugin-Version", pluginVersion)
            // this plugin reads decimal points (0.25); without it the server sends whole numbers, as older plugins need
            .header("X-Plugin-Decimals", "1")
            .header("User-Agent", "ForgeBingo-RuneLite/" + pluginVersion);
    }

    private <T> ApiResult<T> get(HttpUrl url, Class<T> type)
    {
        return execute(builder(url).get().build(), type);
    }

    private <T> ApiResult<T> execute(Request request, Class<T> type)
    {
        return execute(http, request, type);
    }

    private <T> ApiResult<T> execute(OkHttpClient client, Request request, Class<T> type)
    {
        try (Response r = client.newCall(request).execute())
        {
            long retryAfter = Backoff.parseRetryAfterMillis(r.header("Retry-After"));
            String etag = r.header("ETag");
            ResponseBody rb = r.body();
            String text = rb == null ? "" : readLimited(rb);
            if (r.isSuccessful())
            {
                T parsed = null;
                if (type != Void.class && !text.isEmpty())
                {
                    try
                    {
                        parsed = sanitize(gson.fromJson(text, type));
                    }
                    catch (JsonSyntaxException ex)
                    {
                        // 2xx with garbage: treat as transient so we do not lose the event on a bad proxy page.
                        return new ApiResult<>(0, null, "unreadable response", null, null, 0);
                    }
                }
                return new ApiResult<>(r.code(), parsed, null, null, etag, retryAfter);
            }
            String error = null;
            String code = null;
            try
            {
                ApiModels.ErrorBody eb = gson.fromJson(text, ApiModels.ErrorBody.class);
                if (eb != null)
                {
                    code = clip(eb.error);
                    error = clip(eb.message);
                }
            }
            catch (RuntimeException ignored)
            {
                // non-JSON error body
            }
            return new ApiResult<>(r.code(), null, error, code, etag, retryAfter);
        }
        catch (IOException ex)
        {
            return new ApiResult<>(0, null, ex.getClass().getSimpleName(), null, null, 0);
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> T sanitize(T v)
    {
        if (v instanceof ApiModels.BoardsResponse) return (T) Sanitizer.boards((ApiModels.BoardsResponse) v);
        if (v instanceof ApiModels.LeaderboardResponse) return (T) Sanitizer.leaderboard((ApiModels.LeaderboardResponse) v);
        if (v instanceof ApiModels.BoardResponse) return (T) Sanitizer.board((ApiModels.BoardResponse) v);
        if (v instanceof ApiModels.EventResult) return (T) Sanitizer.result((ApiModels.EventResult) v);
        if (v instanceof ApiModels.Me) return (T) Sanitizer.me((ApiModels.Me) v);
        if (v instanceof ApiModels.CatalogueResponse) return (T) Sanitizer.catalogue((ApiModels.CatalogueResponse) v);
        if (v instanceof ApiModels.HelloResponse) return (T) Sanitizer.hello((ApiModels.HelloResponse) v);
        return v;
    }

    /** Server error text is shown to the player and kept with queued events: keep it short. */
    private static String clip(String s)
    {
        if (s == null) return null;
        String t = Sanitizer.str(s);
        return t == null || t.length() <= 200 ? t : t.substring(0, 200);
    }

    private static String readLimited(ResponseBody rb) throws IOException
    {
        okio.BufferedSource source = rb.source();
        source.request(MAX_BODY_BYTES + 1);
        if (source.getBuffer().size() > MAX_BODY_BYTES)
        {
            throw new IOException("response too large");
        }
        return source.readUtf8();
    }
}
