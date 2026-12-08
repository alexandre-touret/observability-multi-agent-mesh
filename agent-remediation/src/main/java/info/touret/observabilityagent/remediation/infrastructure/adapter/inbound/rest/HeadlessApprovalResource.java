package info.touret.observabilityagent.remediation.infrastructure.adapter.inbound.rest;

import info.touret.observabilityagent.remediation.domain.port.inbound.ListRemediationsUseCase;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

@Path("/api/remediation")
@Produces(MediaType.APPLICATION_JSON)
public final class HeadlessApprovalResource {

    private final ListRemediationsUseCase listRemediationsUseCase;

    public HeadlessApprovalResource(ListRemediationsUseCase listRemediationsUseCase) {
        this.listRemediationsUseCase = listRemediationsUseCase;
    }

    @GET
    @Path("/remediations")
    public Response listRemediations() {
        return Response.ok(listRemediationsUseCase.listRemediations()).build();
    }
}
