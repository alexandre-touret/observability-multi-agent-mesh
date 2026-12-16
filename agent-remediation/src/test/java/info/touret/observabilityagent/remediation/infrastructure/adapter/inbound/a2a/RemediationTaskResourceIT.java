package info.touret.observabilityagent.remediation.infrastructure.adapter.inbound.a2a;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;

@QuarkusTest
class RemediationTaskResourceIT {

    @Test
    void shouldAcceptDiagnosedTaskAndPrepareRemediation() {
        given()
                .contentType(ContentType.JSON)
                .body("""
                        {
                            "taskId": "55555555-5555-5555-5555-555555555555",
                            "sourceAgent": "agent-diagnostic",
                            "targetAgent": "agent-remediation",
                            "status": "WORKING",
                            "createdAt": "2026-11-26T10:00:00Z",
                            "updatedAt": "2026-11-26T10:00:00Z",
                            "payload": {
                                "incidentId": "INC-8492",
                                "service": "mock-target-app",
                                "symptoms": ["NullPointerException in PaymentProcessor.java:42"],
                                "logSnippet": "[ERROR] NullPointerException in PaymentProcessor.java:42"
                            },
                            "diagnosis": {
                                "rootCauseSummary": "NullPointerException in PaymentProcessor",
                                "affectedFile": "src/main/java/info/touret/mock/PaymentProcessor.java",
                                "affectedLine": 42,
                                "failureMechanism": "Account is null"
                            }
                        }
                        """)
                .when()
                .post("/api/remediation/tasks")
                .then()
                .statusCode(200)
                .body("taskId", equalTo("55555555-5555-5555-5555-555555555555"))
                .body("status", equalTo("INPUT_REQUIRED"))
                .body("remediation.gitBranch", startsWith("fix/inc-8492"))
                .body("humanApproval.required", equalTo(true));
    }

    @Test
    void shouldRejectDiagnosedTaskWithoutTaskIdWith400ViaBeanValidation() {
        given()
                .contentType(ContentType.JSON)
                .body("""
                        {
                            "sourceAgent": "agent-diagnostic"
                        }
                        """)
                .when()
                .post("/api/remediation/tasks")
                .then()
                .statusCode(400);
    }
}
