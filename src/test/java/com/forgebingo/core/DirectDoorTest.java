package com.forgebingo.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.io.IOException;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/** The direct door (2.1.13): the frequent calls go to the database function plugin_rpc, with the plugin-api function behind it. */
public class DirectDoorTest
{
    private final Gson gson = new Gson();
    private MockWebServer server;
    private ApiClient client;
    private String key = "fb2_test_key";

    @Before
    public void start() throws IOException
    {
        server = new MockWebServer();
        server.start();
        String base = server.url("/plugin-api").toString();
        HttpUrl door = server.url("/rest/v1/rpc/plugin_rpc");
        client = new ApiClient(new OkHttpClient(), gson, () -> base, () -> key, "2.1.13-test", b -> door);
    }

    @After
    public void stop() throws IOException
    {
        server.shutdown();
    }

    private static MockResponse json(String body)
    {
        return new MockResponse().setHeader("Content-Type", "application/json").setBody(body);
    }

    private static final String BOARDS = "{\"status\":200,\"body\":{\"etag\":\"abc\",\"boards\":[{\"teamBoardId\":\"t1\",\"eventId\":\"e1\",\"eventName\":\"Bingo\",\"active\":true}]}}";

    @Test
    public void onlyTheForgeBingoServerHasADoor()
    {
        assertNull(ApiClient.defaultDirect(HttpUrl.parse("https://example.com/functions/v1/plugin-api")));
        assertNull(ApiClient.defaultDirect(HttpUrl.parse("http://localhost:54321/functions/v1/plugin-api")));
        assertNull(ApiClient.defaultDirect(HttpUrl.parse("https://" + ApiClient.DIRECT_HOST + ".evil.example/functions/v1/plugin-api")));
        assertNull(ApiClient.defaultDirect(null));
        HttpUrl door = ApiClient.defaultDirect(HttpUrl.parse("https://" + ApiClient.DIRECT_HOST + "/functions/v1/plugin-api"));
        assertEquals("https://" + ApiClient.DIRECT_HOST + "/rest/v1/rpc/plugin_rpc", door.toString());
    }

    @Test
    public void boardListGoesThroughTheDoorWithTheKeyInTheHeader() throws Exception
    {
        server.enqueue(json(BOARDS));
        ApiResult<ApiModels.BoardsResponse> r = client.boards();
        assertTrue(r.ok());
        assertEquals(1, r.body.boards.size());
        assertEquals("t1", r.body.boards.get(0).teamBoardId);
        RecordedRequest req = server.takeRequest();
        assertEquals("POST", req.getMethod());
        assertEquals("/rest/v1/rpc/plugin_rpc", req.getPath());
        assertEquals("fb2_test_key", req.getHeader("X-API-Key"));
        assertEquals(ApiClient.DIRECT_KEY, req.getHeader("apikey"));
        assertEquals("2.1.13-test", req.getHeader("X-Plugin-Version"));
        JsonObject sent = gson.fromJson(req.getBody().readUtf8(), JsonObject.class);
        assertEquals("boards", sent.get("p_route").getAsString());
        assertFalse("the key is never in the body", sent.toString().contains("fb2_test_key"));
        assertFalse(sent.getAsJsonObject("p_args").has("etag"));
    }

    @Test
    public void anUnchangedListIsNotSentAgain() throws Exception
    {
        server.enqueue(json(BOARDS));
        server.enqueue(json("{\"status\":200,\"body\":{\"same\":true,\"etag\":\"abc\"}}"));
        client.boards();
        ApiResult<ApiModels.BoardsResponse> r = client.boards();
        assertTrue(r.ok());
        assertEquals("the list from before", "t1", r.body.boards.get(0).teamBoardId);
        server.takeRequest();
        JsonObject second = gson.fromJson(server.takeRequest().getBody().readUtf8(), JsonObject.class);
        assertEquals("abc", second.getAsJsonObject("p_args").get("etag").getAsString());
        // changing one answer does not change what is kept
        r.body.boards.clear();
        server.enqueue(json("{\"status\":200,\"body\":{\"same\":true,\"etag\":\"abc\"}}"));
        assertEquals(1, client.boards().body.boards.size());
    }

    @Test
    public void aNewKeyNeverGetsTheOldKeysList() throws Exception
    {
        server.enqueue(json(BOARDS));
        client.boards();
        key = "fb2_other_key";
        server.enqueue(json("{\"status\":200,\"body\":{\"etag\":\"zzz\",\"boards\":[]}}"));
        ApiResult<ApiModels.BoardsResponse> r = client.boards();
        assertTrue(r.body.boards.isEmpty());
        server.takeRequest();
        RecordedRequest second = server.takeRequest();
        assertEquals("fb2_other_key", second.getHeader("X-API-Key"));
        assertFalse(gson.fromJson(second.getBody().readUtf8(), JsonObject.class).getAsJsonObject("p_args").has("etag"));
    }

    @Test
    public void aRefusalComesBackAsTheFunctionWouldHaveGivenIt() throws Exception
    {
        server.enqueue(json("{\"status\":401,\"error\":\"api_key_revoked\",\"message\":\"This key was revoked\"}"));
        ApiResult<ApiModels.BoardsResponse> r = client.boards();
        assertEquals(401, r.status);
        assertEquals("api_key_revoked", r.errorCode);
        assertEquals(1, server.getRequestCount());

        server.enqueue(json("{\"status\":429,\"error\":\"rate_limited\",\"message\":\"Too many requests\",\"retryAfter\":42}"));
        ApiResult<ApiModels.Me> me = client.me();
        assertEquals(429, me.status);
        assertEquals(42_000L, me.retryAfterMillis);
        assertEquals("no second try through the function", 2, server.getRequestCount());
    }

    @Test
    public void aMissingDoorFallsBackToTheFunctionAndIsLeftAlone() throws Exception
    {
        server.enqueue(new MockResponse().setResponseCode(404).setBody("{\"code\":\"PGRST202\",\"message\":\"no function\"}"));
        server.enqueue(json("{\"boards\":[{\"teamBoardId\":\"t9\",\"eventId\":\"e1\",\"active\":true}]}"));
        ApiResult<ApiModels.BoardsResponse> r = client.boards();
        assertTrue(r.ok());
        assertEquals("t9", r.body.boards.get(0).teamBoardId);
        assertEquals("/rest/v1/rpc/plugin_rpc", server.takeRequest().getPath());
        assertEquals("/plugin-api/v1/boards", server.takeRequest().getPath());
        // the next call does not knock again
        server.enqueue(json("{\"boards\":[]}"));
        client.boards();
        assertEquals("/plugin-api/v1/boards", server.takeRequest().getPath());
    }

    @Test
    public void aDoorInTroubleFallsBackOnceButIsTriedAgain() throws Exception
    {
        server.enqueue(new MockResponse().setResponseCode(500).setBody("{\"code\":\"57014\",\"message\":\"canceling statement\"}"));
        server.enqueue(json("{\"eventId\":\"11111111-1111-4111-8111-111111111111\",\"duplicate\":false}"));
        GameEvent e = new GameEvent();
        e.id = "11111111-1111-4111-8111-111111111111";
        e.sourceType = GameEvent.KC;
        e.sourceName = "Zulrah";
        e.rsn = "Test Player";
        e.accountHash = "123";
        e.occurredAt = "2026-10-07T12:00:00Z";
        assertTrue(client.sendEvent(e).ok());
        RecordedRequest first = server.takeRequest();
        JsonObject sent = gson.fromJson(first.getBody().readUtf8(), JsonObject.class);
        assertEquals("game-event", sent.get("p_route").getAsString());
        assertEquals("11111111-1111-4111-8111-111111111111", sent.getAsJsonObject("p_args").getAsJsonObject("event").get("eventId").getAsString());
        assertEquals("/plugin-api/v1/game-events", server.takeRequest().getPath());
        server.enqueue(json("{\"status\":200,\"body\":{\"eventId\":\"11111111-1111-4111-8111-111111111111\",\"duplicate\":true}}"));
        assertNotNull(client.sendEvent(e).body);
        assertEquals("/rest/v1/rpc/plugin_rpc", server.takeRequest().getPath());
    }

    @Test
    public void picturesNeverUseTheDoor() throws Exception
    {
        server.enqueue(json("{\"items\":[]}"));
        client.catalogueItems();
        assertEquals("/plugin-api/v1/catalogue/items", server.takeRequest().getPath());
    }
}
