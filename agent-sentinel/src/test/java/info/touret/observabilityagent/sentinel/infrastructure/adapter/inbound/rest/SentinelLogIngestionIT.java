package info.touret.observabilityagent.sentinel.infrastructure.adapter.inbound.rest;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;

@QuarkusTest
class SentinelLogIngestionIT {

    @Test
    void shouldAcceptLogViaRestAndReturnStatus() {
        given()
                .contentType(ContentType.JSON)
                .body("""
                        {
                            "service": "mock-target-app",
                            "logMessage": "2026-11-26 10:00:00 [ERROR] NullPointerException at line 42"
                        }
                        """)
                .when()
                .post("/api/sentinel/logs")
                .then()
                .statusCode(202)
                .body("actionTaken", anyOf(is("TASK_SUBMITTED"), is("DROPPED_ALREADY_ACTIVE")));

        given()
                .when()
                .get("/api/sentinel/status")
                .then()
                .statusCode(200)
                .body("activeIncident", notNullValue());

        given()
                .when()
                .get("/api/sentinel/tasks")
                .then()
                .statusCode(200);
    }

    @Test
    void shouldRejectInvalidLogRequestWith400ViaBeanValidation() {
        given()
                .contentType(ContentType.JSON)
                .body("""
                        {
                            "service": "mock-target-app"
                        }
                        """)
                .when()
                .post("/api/sentinel/logs")
                .then()
                .statusCode(400);
    }
}
