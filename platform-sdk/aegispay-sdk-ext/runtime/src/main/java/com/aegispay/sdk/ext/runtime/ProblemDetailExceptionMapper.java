package com.aegispay.sdk.ext.runtime;

import com.aegispay.sdk.apicompat.ProblemException;
import com.aegispay.sdk.core.ProblemDetail;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

@Provider
public class ProblemDetailExceptionMapper implements ExceptionMapper<ProblemException> {
    public static final MediaType PROBLEM_JSON = MediaType.valueOf("application/problem+json");

    @Override
    public Response toResponse(ProblemException exception) {
        ProblemDetail problem = exception.problem();
        return Response.status(problem.status())
                .type(PROBLEM_JSON)
                .entity(problem)
                .build();
    }
}
