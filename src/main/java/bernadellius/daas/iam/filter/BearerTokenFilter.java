package bernadellius.daas.iam.filter;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.stream.Collectors;

import org.jboss.logging.Logger;

import bernadellius.daas.foundation.thread.ThreadInfo;
import bernadellius.daas.foundation.web.response.ErrorResponse;
import bernadellius.daas.iam.client.AuthenticationClient;
import jakarta.annotation.Priority;
import jakarta.inject.Inject;
import jakarta.ws.rs.HttpMethod;
import jakarta.ws.rs.NotAuthorizedException;
import jakarta.ws.rs.Priorities;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.container.ContainerResponseContext;
import jakarta.ws.rs.container.ContainerResponseFilter;
import jakarta.ws.rs.container.PreMatching;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.Response.Status;
import jakarta.ws.rs.ext.Provider;

/**
 * Bearer Token Filter implementation.
 *
 * @since 0.1.0
 */
@Provider
@Priority(Priorities.AUTHENTICATION)
@PreMatching
public class BearerTokenFilter implements ContainerRequestFilter, ContainerResponseFilter
{
    // Exception paths that require free passage without authentication or authorization checks
    public static final String AUTHENTICATION_PATH = "/api/security/authentications"; // Authentication
    public static final String TOKENS_PATH = "/tokens"; // Authentication (tokens) refreshing
    public static final String PUBSUB_EVENT_PATH = "/pubsub/events"; // Event delivery

    public static final String THREAD_INFO_ENTITY_AS_TEXT_PATCH_NULL_SUPPORT = "__entityTextPatchNullSupport";
    public static final String THREAD_INFO_AUTHORIZATION_TIME = "__AuthorizationTime";

    @Inject
    Logger log;

    @Inject
    AuthenticationClient authenticationClient;

    @Override
    public void filter(ContainerRequestContext requestContext) throws IOException
    {
        var start = System.currentTimeMillis();

        setThreadName();

        var path = requestContext.getUriInfo().getPath();
        var method = requestContext.getMethod();

        if (path.equals(AUTHENTICATION_PATH)) // Authentication, do anything, let the flow go...
        {
            return;
        }
        else if (path.startsWith(AUTHENTICATION_PATH) && path.endsWith(TOKENS_PATH)) // Refresh token, do anything, let the flow go...
        {
            return;
        }
        else if (path.endsWith(PUBSUB_EVENT_PATH)) // Event delivery, do anything, let the flow go...
        {
            return;
        }

        var authorization = requestContext.getHeaderString(HttpHeaders.AUTHORIZATION);

        if (authorization == null)
        {
            var error = ErrorResponse
                    .builder()

                    .withId(UUID.randomUUID().toString())
                    .withCode("missing_credentials")
                    .withStatus(Status.UNAUTHORIZED.getStatusCode())
                    .withTitle("Application credentials is missing")
                    .withDetail("Application credentials is missing; optional, if the service requires user credentials, it is also missing")

                    .build();

            var logMessage = "TotalExecutionTime=%.3f; HttpStatus=%d:%s; Path=%s; ResponseMessage=%s"
                    .formatted((float) (System.currentTimeMillis() - start) / 1000, Status.UNAUTHORIZED.getStatusCode(), Status.UNAUTHORIZED, path, error.getDetail());

            log.info(logMessage);

            var response = Response.status(Status.UNAUTHORIZED).entity(error).build();

            throw new NotAuthorizedException(response);
        }

        try
        {
            // Any other path will be authenticated (authorized) first
            var authentication = authenticationClient.authorize(authorization);
            if (authentication.isPresent())
            {
                // Setups the security context for this authenticated request.
                var principal = new IamPrincipal(authentication.get());
                var ctx = new SecurityContextImpl(principal, requestContext.getSecurityContext().isSecure(), authorization);
                requestContext.setSecurityContext(ctx);
            }

            // NULL support for PATCH methods
            if (HttpMethod.PATCH.equalsIgnoreCase(method))
            {
                var text = parseEntityAsText(requestContext);
                ThreadInfo.current().put(THREAD_INFO_ENTITY_AS_TEXT_PATCH_NULL_SUPPORT, text);
            }

            // Sets the time it took to check authorization (execution time of this filter).
            ThreadInfo.current().put(THREAD_INFO_AUTHORIZATION_TIME, Long.valueOf(System.currentTimeMillis() - start));
        }
        catch (NotAuthorizedException e)
        {
            var error = (ErrorResponse) e.getResponse().getEntity();

            var logMessage = "TotalExecutionTime=%.3f; HttpStatus=%d:%s; Path=%s; ResponseMessage=%s"
                    .formatted((float) (System.currentTimeMillis() - start) / 1000, Status.UNAUTHORIZED.getStatusCode(), Status.UNAUTHORIZED, path, error.getDetail());

            log.info(logMessage);

            throw e;
        }

        // The caller is authorized, let the flow go...
    }

    @Override
    public void filter(ContainerRequestContext requestContext, ContainerResponseContext responseContext) throws IOException
    {
        ThreadInfo.unbind(); // Cleaning thread local data
    }

    private String parseEntityAsText(ContainerRequestContext requestContext)
    {
        String result = null;

        if (requestContext.hasEntity())
        {
            try
            {
                var cloner = new ByteArrayOutputStream();
                var currentEntity = requestContext.getEntityStream();

                currentEntity.transferTo(cloner);

                var newEntity = new ByteArrayInputStream(cloner.toByteArray());
                requestContext.setEntityStream(newEntity);

                var tmpEntity = new ByteArrayInputStream(cloner.toByteArray());
                var br = new BufferedReader(new InputStreamReader(tmpEntity, StandardCharsets.UTF_8));

                result = br.lines().collect(Collectors.joining("\n"));

                br.close();
                tmpEntity.close();
                currentEntity.close();
                cloner.close();
            }
            catch (IOException e)
            {
                e.printStackTrace();
            }
        }

        return result;
    }

    private void setThreadName()
    {
        var oldThreadName = Thread.currentThread().getName();
        var newThreadName = "controller-%02d".formatted(Integer.valueOf(oldThreadName.substring(oldThreadName.lastIndexOf("-") + 1)));
        Thread.currentThread().setName(newThreadName);
    }
}