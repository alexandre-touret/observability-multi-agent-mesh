package info.touret.observabilityagent.remediation.infrastructure.adapter.inbound.rest;

import info.touret.observabilityagent.remediation.domain.port.inbound.ListRemediationsUseCase;
import info.touret.observabilityagent.remediation.infrastructure.adapter.inbound.rest.api.HeadlessApprovalApi;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.core.Response;

import java.util.Objects;

/**
 * Inbound REST adapter for listing remediations implementing OpenAPI-generated {@link HeadlessApprovalApi}.
 */
@ApplicationScoped
public final class HeadlessApprovalResource implements HeadlessApprovalApi {

    private final ListRemediationsUseCase listRemediationsUseCase;

    public HeadlessApprovalResource(ListRemediationsUseCase listRemediationsUseCase) {
        this.listRemediationsUseCase = Objects.requireNonNull(listRemediationsUseCase, "listRemediationsUseCase must not be null");
    }

    @Override
    public Response listRemediations() {
        return Response.ok(listRemediationsUseCase.listRemediations()).build();
    }
}
