package bernadellius.daas.iam.filter;

import static java.util.Objects.isNull;
import static java.util.Objects.nonNull;

import java.io.IOException;
import java.util.Arrays;
import java.util.UUID;

import org.jboss.logging.Logger;

import bernadellius.daas.foundation.web.response.ErrorResponse;
import bernadellius.daas.iam.domain.ApplicationPermission;
import bernadellius.daas.iam.domain.ApplicationPermissionStatus;
import bernadellius.daas.iam.domain.PermissionStatus;
import bernadellius.daas.iam.domain.UserPermission;
import bernadellius.daas.iam.domain.UserPermissionStatus;
import jakarta.annotation.Priority;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.ws.rs.ForbiddenException;
import jakarta.ws.rs.NotAuthorizedException;
import jakarta.ws.rs.Priorities;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.container.ResourceInfo;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.Response.Status;
import jakarta.ws.rs.core.SecurityContext;
import jakarta.ws.rs.ext.Provider;

/**
 * Roles Allowed Filter implementation.
 *
 * @since 0.1.0
 */
@Provider
@Priority(Priorities.AUTHORIZATION)
public class RolesAllowedFilter implements ContainerRequestFilter
{
    public static final String AUTHENTICATION_PATH = "/api/security/authentications";
    public static final String TOKENS_PATH = "/tokens";
    public static final String THREAD_INFO_AUTHENTICATION = "__authentication";

    @Inject
    Logger log;

    @Context
    ResourceInfo resourceInfo;

    @Inject
    SecurityContext securityContext;

    @Override
    public void filter(ContainerRequestContext requestContext) throws IOException
    {
        var start = System.currentTimeMillis();

        var path = requestContext.getUriInfo().getPath();

        if (path.equals(AUTHENTICATION_PATH)) // Authentication, do anything, let the flow go...
        {
            return;
        }
        else if (path.startsWith(AUTHENTICATION_PATH) && path.endsWith(TOKENS_PATH)) // Refresh token, do anything, let the flow go...
        {
            return;
        }

        var rolesAllowedAnnotation = resourceInfo.getResourceClass().getAnnotation(RolesAllowed.class);
        if (nonNull(rolesAllowedAnnotation) && rolesAllowedAnnotation.value().length > 0) // The endpoint needs permission assigned to run.
        {
            var authentication = ((IamPrincipal) securityContext.getUserPrincipal()).getAuthentication();
            if (isNull(authentication) || isNull(authentication.getApplication()) || isNull(authentication.getApplication().getPermissions())
                    || authentication.getApplication().getPermissions().isEmpty())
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

            var accessGranted = false;

            var roles = Arrays.asList(rolesAllowedAnnotation.value());
            for (String role : roles)
            {
                if (accessGranted)
                {
                    break;
                }

                for (ApplicationPermission ap : authentication.getApplication().getPermissions())
                {
                    if (ap.getStatus() == ApplicationPermissionStatus.ACTIVE && ap.getPermission().getStatus() == PermissionStatus.ACTIVE
                            && role.equalsIgnoreCase(ap.getPermission().getName()))
                    {
                        accessGranted = true;
                        break;
                    }
                }
            }

            if (!accessGranted)
            {
                var error = ErrorResponse
                        .builder()

                        .withId(UUID.randomUUID().toString())
                        .withCode("permission_not_assigned")
                        .withStatus(Status.FORBIDDEN.getStatusCode())
                        .withTitle("Application permission is missing")
                        .withDetail("The client application must have at least one of the permissions required to access this service; [%s]".formatted(String.join(", ", roles)))

                        .build();

                var logMessage = "TotalExecutionTime=%.3f; HttpStatus=%d:%s; Path=%s; ResponseMessage=%s"
                        .formatted((float) (System.currentTimeMillis() - start) / 1000, Status.FORBIDDEN.getStatusCode(), Status.FORBIDDEN, path, error.getDetail());

                log.info(logMessage);

                var response = Response.status(Status.FORBIDDEN).entity(error).build();

                throw new ForbiddenException(response);
            }

            // Validates the user if it exists.
            if (nonNull(authentication.getUser()))
            {
                accessGranted = false;

                for (String role : roles)
                {
                    if (accessGranted)
                    {
                        break;
                    }

                    for (UserPermission ap : authentication.getUser().getPermissions())
                    {
                        if (ap.getStatus() == UserPermissionStatus.ACTIVE && ap.getPermission().getStatus() == PermissionStatus.ACTIVE
                                && role.equalsIgnoreCase(ap.getPermission().getName()))
                        {
                            accessGranted = true;
                            break;
                        }
                    }
                }

                if (!accessGranted)
                {
                    var error = ErrorResponse
                            .builder()

                            .withId(UUID.randomUUID().toString())
                            .withCode("permission_not_assigned")
                            .withStatus(Status.FORBIDDEN.getStatusCode())
                            .withTitle("User permission is missing")
                            .withDetail("The user must have at least one of the permissions required to access this service; [%s]".formatted(String.join(", ", roles)))

                            .build();

                    var logMessage = "TotalExecutionTime=%.3f; HttpStatus=%d:%s; Path=%s; ResponseMessage=%s"
                            .formatted((float) (System.currentTimeMillis() - start) / 1000, Status.FORBIDDEN.getStatusCode(), Status.FORBIDDEN, path, error.getDetail());

                    log.info(logMessage);

                    var response = Response.status(Status.FORBIDDEN).entity(error).build();

                    throw new ForbiddenException(response);
                }
            }

        }

        // The caller is authorized, let the flow go...
    }
}