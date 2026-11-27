package info.touret.observabilityagent.remediation.infrastructure.adapter.inbound.rest;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;

@QuarkusTest
class HeadlessApprovalResourceIT {

    @Test
    void shouldListTasksAndRemediationsAndHandleApproval() {
        // 1. Submit a diagnosed task
        String taskId = "88888888-8888-8888-8888-888888888888";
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
                                "incidentId": "INC-9999",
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

        // 2. Query list of tasks
        given()
                .when()
                .get("/api/remediation/tasks")
                .then()
                .statusCode(200)
                .body("size()", greaterThanOrEqualTo(1));

        // 3. Query list of remediations
        given()
                .when()
                .get("/api/remediation/remediations")
                .then()
                .statusCode(200);

        // 4. Query single task
        given()
                .when()
                .get("/api/remediation/tasks/" + taskId)
                .then()
                .statusCode(200)
                .body("status", equalTo("INPUT_REQUIRED"))
                .body("remediation", notNullValue());

        // 5. Submit APPROVE decision
        given()
                .contentType(ContentType.JSON)
                .body("""
                        {
                            "decision": "APPROVE",
                            "decidedBy": "alexandre",
                            "reviewerNotes": "Ready to ship"
                        }
                        """)
                .when()
                .post("/api/remediation/tasks/" + taskId + "/approval")
                .then()
                .statusCode(200)
                .body("status", equalTo("COMPLETED"));
    }
}
