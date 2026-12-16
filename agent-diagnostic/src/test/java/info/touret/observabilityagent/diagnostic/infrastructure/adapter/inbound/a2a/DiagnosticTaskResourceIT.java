package info.touret.observabilityagent.diagnostic.infrastructure.adapter.inbound.a2a;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;

@QuarkusTest
class DiagnosticTaskResourceIT {

    @Test
    void shouldAcceptTaskAndReturnDiagnosis() {
        given()
                .contentType(ContentType.JSON)
                .body("""
                        {
                            "taskId": "22222222-2222-2222-2222-222222222222",
                            "sourceAgent": "agent-sentinel",
                            "targetAgent": "agent-diagnostic",
                            "status": "SUBMITTED",
                            "createdAt": "2026-11-26T10:00:00Z",
                            "updatedAt": "2026-11-26T10:00:00Z",
                            "payload": {
                                "incidentId": "INC-8492",
                                "service": "mock-target-app",
                                "symptoms": ["NullPointerException in PaymentProcessor.java:42"],
                                "logSnippet": "[ERROR] NullPointerException in PaymentProcessor.java:42"
                            }
                        }
                        """)
                .when()
                .post("/api/diagnostic/tasks")
                .then()
                .statusCode(200)
                .body("taskId", equalTo("22222222-2222-2222-2222-222222222222"))
                .body("status", anyOf(is("WORKING"), is("FAILED")));

        given()
                .when()
                .get("/api/diagnostic/tasks")
                .then()
                .statusCode(200);

        given()
                .when()
                .get("/api/diagnostic/tasks/22222222-2222-2222-2222-222222222222")
                .then()
                .statusCode(200)
                .body("taskId", equalTo("22222222-2222-2222-2222-222222222222"));
    }

    @Test
    void shouldRejectTaskWithMissingPayloadWith400ViaBeanValidation() {
        given()
                .contentType(ContentType.JSON)
                .body("""
                        {
                            "taskId": "22222222-2222-2222-2222-222222222222",
                            "sourceAgent": "agent-sentinel"
                        }
                        """)
                .when()
                .post("/api/diagnostic/tasks")
                .then()
                .statusCode(400);
    }
}
