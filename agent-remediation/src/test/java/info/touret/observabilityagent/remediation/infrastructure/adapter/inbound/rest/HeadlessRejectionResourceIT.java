package info.touret.observabilityagent.remediation.infrastructure.adapter.inbound.rest;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;

@QuarkusTest
class HeadlessRejectionResourceIT {

    @Test
    void shouldHandleRejectionDecision() {
        String taskId = "99999999-9999-9999-9999-999999999999";
        given()
                .contentType(ContentType.JSON)
                .body("""
                        {
                            "taskId": "%s",
                            "sourceAgent": "agent-diagnostic",
                            "targetAgent": "agent-remediation",
                            "status": "WORKING",
                            "createdAt": "2026-11-26T10:00:00Z",
                            "updatedAt": "2026-11-26T10:00:00Z",
                            "payload": {
                                "incidentId": "INC-7777",
                                "service": "mock-target-app",
                                "symptoms": ["NPE at 42"],
                                "logSnippet": "[ERROR] NPE"
                            },
                            "diagnosis": {
                                "rootCauseSummary": "Null account",
                                "affectedFile": "src/main/java/info/touret/mock/PaymentProcessor.java",
                                "affectedLine": 42,
                                "failureMechanism": "Account is null"
                            }
                        }
                        """.formatted(taskId))
                .when()
                .post("/api/remediation/tasks")
                .then()
                .statusCode(200)
                .body("status", equalTo("INPUT_REQUIRED"));

        // Submit REJECT decision
        given()
                .contentType(ContentType.JSON)
                .body("""
                        {
                            "decision": "REJECT",
                            "decidedBy": "alexandre",
                            "reviewerNotes": "Disapproved"
                        }
                        """)
                .when()
                .post("/api/remediation/tasks/" + taskId + "/approval")
                .then()
                .statusCode(200)
                .body("status", equalTo("REJECTED"));
    }
}
