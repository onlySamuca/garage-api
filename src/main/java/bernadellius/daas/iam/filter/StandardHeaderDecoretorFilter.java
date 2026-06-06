package bernadellius.daas.iam.filter;

import java.io.IOException;

import jakarta.annotation.Priority;
import jakarta.ws.rs.Priorities;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerResponseContext;
import jakarta.ws.rs.container.ContainerResponseFilter;
import jakarta.ws.rs.ext.Provider;

/**
 * StandardHeaderDecoretor filter implementation.
 * <p>
 * Adds the default headers to the response.
 *
 * @since 0.1.0
 */
@Provider
@Priority(Priorities.HEADER_DECORATOR)
public class StandardHeaderDecoretorFilter implements ContainerResponseFilter
{
    @Override
    public void filter(ContainerRequestContext requestContext, ContainerResponseContext responseContext) throws IOException
    {
        /**
         * Access-Control-Expose-Headers: *
         *
         * Adds the default 'Access-Control-Expose-Headers' header so that the frontend UI application can access all the headers that the API sends
         * to be consumed by the client side.
         */
        responseContext.getHeaders().add("Access-Control-Expose-Headers", "*");

        /**
         * X-Content-Type-Options: nosniff
         *
         * Adds the default 'X-Content-Type-Options: nosniff' header so that the frontend UI application do not attempt to guess the format of the
         * data being received.
         */
        responseContext.getHeaders().add("X-Content-Type-Options", "nosniff");
    }
}
