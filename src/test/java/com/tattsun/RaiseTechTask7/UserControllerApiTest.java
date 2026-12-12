package com.tattsun.RaiseTechTask7;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

/**
 * UserController の API を、組み込み Tomcat を実際に起動して HTTP で確認するテスト。
 * データは UserController 内の固定データだけで、POST / PATCH / DELETE は値を書き換えない。
 * テストではテスト用の値だけを送り、固定データが変わらないことも確認する。
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class UserControllerApiTest {

    @LocalServerPort
    int port;

    @Autowired
    ObjectMapper objectMapper;

    private final HttpClient client = HttpClient.newHttpClient();

    private HttpResponse<String> send(String method, String path, String jsonBody) throws Exception {
        HttpRequest.BodyPublisher body = jsonBody == null
                ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(jsonBody);
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .method(method, body);
        if (jsonBody != null) {
            builder.header("Content-Type", "application/json");
        }
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void getExistingProfileReturns200() throws Exception {
        HttpResponse<String> res = send("GET", "/profiles/1", null);

        assertThat(res.statusCode()).isEqualTo(200);
        JsonNode json = objectMapper.readTree(res.body());
        assertThat(json.get("id").asInt()).isEqualTo(1);
        assertThat(json.get("name").asText()).isEqualTo("Taro Inaba");
    }

    @Test
    void getUnknownProfileReturns404() throws Exception {
        assertThat(send("GET", "/profiles/999", null).statusCode()).isEqualTo(404);
    }

    @Test
    void getProfilesWithoutIdIsNotMapped() throws Exception {
        // 現在のコードには一覧取得(GET /profiles)はなく、POST だけが割り当てられている
        assertThat(send("GET", "/profiles", null).statusCode()).isEqualTo(405);
    }

    @Test
    void postValidProfileReturns201WithLocation() throws Exception {
        HttpResponse<String> res = send("POST", "/profiles",
                "{\"name\":\"Test User\",\"birthDate\":\"2000-01-01\"}");

        assertThat(res.statusCode()).isEqualTo(201);
        assertThat(res.headers().firstValue("Location"))
                .hasValue("http://localhost:8080/profiles?name=Test%20User&birthDate=2000-01-01");
        assertThat(objectMapper.readTree(res.body()).get("message").asText())
                .isEqualTo("UserProfile successfully created");
    }

    @Test
    void postBlankNameReturns400() throws Exception {
        HttpResponse<String> res = send("POST", "/profiles", "{\"name\":\"\",\"birthDate\":\"2000-01-01\"}");

        assertThat(res.statusCode()).isEqualTo(400);
        assertThat(res.body()).isEqualTo("Name cannot be blank");
    }

    @Test
    void postMissingBirthDateReturns400() throws Exception {
        HttpResponse<String> res = send("POST", "/profiles", "{\"name\":\"Test User\"}");

        assertThat(res.statusCode()).isEqualTo(400);
        assertThat(res.body()).isEqualTo("birthDate cannot be blank");
    }

    @Test
    void patchProfileReturns200() throws Exception {
        HttpResponse<String> res = send("PATCH", "/profiles/1",
                "{\"name\":\"Test User\",\"birthDate\":\"2000-01-01\"}");

        assertThat(res.statusCode()).isEqualTo(200);
        assertThat(objectMapper.readTree(res.body()).get("message").asText())
                .isEqualTo("UserProfile successfully updated");
    }

    @Test
    void deleteProfileReturns204() throws Exception {
        HttpResponse<String> res = send("DELETE", "/profiles/1", null);

        assertThat(res.statusCode()).isEqualTo(204);
        assertThat(res.body()).isEmpty();
    }

    @Test
    void writeRequestsDoNotChangeStoredProfiles() throws Exception {
        send("POST", "/profiles", "{\"name\":\"Test User\",\"birthDate\":\"2000-01-01\"}");
        send("PATCH", "/profiles/2", "{\"name\":\"Test User\",\"birthDate\":\"2000-01-01\"}");
        send("DELETE", "/profiles/3", null);

        assertThat(objectMapper.readTree(send("GET", "/profiles/2", null).body()).get("name").asText())
                .isEqualTo("Ichiro Matsumoto");
        assertThat(objectMapper.readTree(send("GET", "/profiles/3", null).body()).get("name").asText())
                .isEqualTo("Jiro Masuda");
    }
}
