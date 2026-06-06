package bernadellius.daas.iam.controller;

import static java.util.Objects.isNull;
import static java.util.Objects.nonNull;

import java.net.URI;
import java.time.ZonedDateTime;
import java.util.UUID;
import java.util.stream.Collectors;

import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import bernadellius.daas.garage.core.CommandLineOptions;
import bernadellius.daas.foundation.web.response.ErrorResponse;
import bernadellius.daas.iam.domain.User;
import bernadellius.daas.iam.client.ApplicationClient;
import bernadellius.daas.iam.client.AuthenticationClient;
import bernadellius.daas.iam.client.UserClient;
import bernadellius.daas.iam.domain.Authentication;
import bernadellius.daas.iam.domain.AuthenticationEnvironment;
import bernadellius.daas.iam.domain.TokenType;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.PATCH;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.Response.Status;

/**
 * Authentication endpoint controller.
 *
 * @since 0.1.0
 */
@RolesAllowed("iam")
@Path("/api/security/authentications")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class AuthenticationController
{
    @Inject
    Logger log;

    @Inject
    CommandLineOptions cmd;

    @Inject
    ApplicationClient applicationClient;

    @Inject
    UserClient userClient;

    @Inject
    AuthenticationClient authenticationClient;

    @ConfigProperty(name = "app.datasource.connection.statements.page-size")
    Long pageSize;

    @POST
    public Response createAuthentication(Authentication authentication)
    {
        var now = ZonedDateTime.now();
        var start = System.currentTimeMillis();
        var application = authentication.getApplication();
        var user = authentication.getUser();
        var scopes = authentication.getScopes();

        if (isNull(application) || isBlank(application.getId()) || isBlank(application.getSecret()))
        {
            var error = ErrorResponse
                    .builder()
                    .withId(UUID.randomUUID().toString())
                    .withCode("invalid_parameters")
                    .withStatus(Status.BAD_REQUEST.getStatusCode())
                    .withTitle("Invalid or missing parameters")
                    .withCreatedAt(now)
                    .build();

            var logMessage = "TotalExecutionTime=%.3f; ApplicationID=%s; UserID=%s; UserIdentity=%s; Scopes=%s; HttpStatus=%d:%s; ResponseMessage=%s"
                    .formatted((float) (System.currentTimeMillis() - start) / 1000, nonNull(application) ? application.getId() : null, nonNull(user) ? user.getId() : null,
                            nonNull(user) ? user.getIdentity() : null,
                            nonNull(scopes) ? (!scopes.isEmpty() ? scopes.stream().map(s -> s.getScope().getName()).collect(Collectors.joining(",")) : null) : null,
                            Status.BAD_REQUEST.getStatusCode(), Status.BAD_REQUEST, error.getTitle());

            log.info(logMessage);

            return Response.status(Status.BAD_REQUEST).entity(error).build();
        }

        var app = applicationClient.fetch(authentication.getApplication().getId());

        // If the application is found, try to authenticate with its credentials
        if (app.isEmpty())
        {
            var error = ErrorResponse
                    .builder()
                    .withId(UUID.randomUUID().toString())
                    .withCode("invalid_application_credentials")
                    .withStatus(Status.UNAUTHORIZED.getStatusCode())
                    .withTitle("Application credentials are invalid")
                    .withCreatedAt(now)
                    .build();

            var logMessage = "TotalExecutionTime=%.3f; ApplicationID=%s; UserID=%s; UserIdentity=%s; Scopes=%s; HttpStatus=%d:%s; ResponseMessage=%s"
                    .formatted((float) (System.currentTimeMillis() - start) / 1000, nonNull(application) ? application.getId() : null, nonNull(user) ? user.getId() : null,
                            nonNull(user) ? user.getIdentity() : null,
                            nonNull(scopes) ? (!scopes.isEmpty() ? scopes.stream().map(s -> s.getScope().getName()).collect(Collectors.joining(",")) : null) : null,
                            Status.UNAUTHORIZED.getStatusCode(), Status.UNAUTHORIZED, error.getTitle());

            log.info(logMessage);

            return Response.status(Status.UNAUTHORIZED).entity(error).build();
        }

        // Clears the application secret
        authentication
                .setApplication(app
                        .get()
                        .setSecret(null) // Preventing this value from being displayed, registered, logged in, etc.
                        .setSecretTransferEncoding(null));

        var validateUserExecutionTime = 0L;

        if (nonNull(user))
        {
            validateUserExecutionTime = System.currentTimeMillis() - start;

            // Search the repository for the user and create it if not found, which means this is the first time he has authenticated to the
            // application.
            var userOptional = userClient.fetchByIdentity(user.getIdentity());
            if (userOptional.isPresent())
            {
                authentication.setUser(userOptional.get());
            }
            else
            {
                var newUser = User

                        .builder()

                        .from(user) // Copy constructor

                        .withIdentity(user.getIdentity().toLowerCase())
                        .withCreatedByApplicationId(application.getId())

                        .build();

                var entity = userClient.create(newUser);

                authentication.setUser(entity);
            }
        }

        // Sets the environment.
        authentication.setEnvironment(AuthenticationEnvironment.from(cmd.getEnvironment()));

        // Client Application authenticated by its credentials, Optionally User was authenticated as well.
        // FIXME: authentication should be done by AuthenticationService
        var newAuthenticvation = authenticationClient.create(authentication);

        var logMessage = "TotalExecutionTime=%.3f; ValidateUserExecutionTime=%.3f; AuthenticationID=%s; ApplicationID=%s; ApplicationName=%s; UserID=%s; UserIdentity=%s; Scopes=%s; HttpStatus=%d:%s"
                .formatted((float) (System.currentTimeMillis() - start) / 1000, validateUserExecutionTime > 0L ? (float) validateUserExecutionTime / 1000 : 0,
                        newAuthenticvation.getId(), newAuthenticvation.getApplication().getId(), newAuthenticvation.getApplication().getName(),
                        nonNull(user) ? newAuthenticvation.getUser().getId() : null, nonNull(user) ? user.getIdentity() : null,
                        nonNull(scopes) ? (!scopes.isEmpty() ? scopes.stream().map(s -> s.getScope().getName()).collect(Collectors.joining(",")) : null) : null,
                        Status.CREATED.getStatusCode(), Status.CREATED);

        log.info(logMessage);

        return Response.created(URI.create("/api/security/authentications/" + newAuthenticvation.getId())).entity(newAuthenticvation).build();
    }

    @GET
    public Response findAuthenticationByExample(

            @HeaderParam("Range") final String range)
    {
        return Response.status(Status.METHOD_NOT_ALLOWED).build();
    }

    @GET
    @Path("/{id}")
    public Response fetchAuthenticationById(@HeaderParam(HttpHeaders.AUTHORIZATION) String authorization, @PathParam("id") String id)
    {
        var start = System.currentTimeMillis();

        var value = authenticationClient.fetch(id);
        if (value.isPresent())
        {
            var entity = value.get();
            var logMessage = "TotalExecutionTime=%.3f; AuthenticationID=%s; Status=%s; HttpStatus=%d:%s"
                    .formatted((float) (System.currentTimeMillis() - start) / 1000, entity.getId(), entity.getStatus().toString().toLowerCase(), Status.OK.getStatusCode(),
                            Status.OK);

            log.info(logMessage);

            return Response.ok(entity).build();
        }
        else
        {
            var logMessage = "TotalExecutionTime=%.3f; AuthenticationID=%s; HttpStatus=%d:%s"
                    .formatted((float) (System.currentTimeMillis() - start) / 1000, id, Status.NOT_FOUND.getStatusCode(), Status.NOT_FOUND);

            log.info(logMessage);

            return Response.status(Status.NOT_FOUND).build();
        }
    }

    @PATCH
    @Path("/{id}")
    public Response patchAuthenticationById(@HeaderParam(HttpHeaders.AUTHORIZATION) String authorization, @PathParam("id") String id, Authentication authentication)
    {
        return Response.status(Status.METHOD_NOT_ALLOWED).build();
    }

    @PUT
    @Path("/{id}")
    public Response updateAuthenticationById(@HeaderParam(HttpHeaders.AUTHORIZATION) String authorization, @PathParam("id") String id, Authentication authentication)
    {
        return Response.status(Status.METHOD_NOT_ALLOWED).build();
    }

    @DELETE
    @Path("/{id}")
    public Response deleteAuthenticationById(@HeaderParam(HttpHeaders.AUTHORIZATION) String authorization, @PathParam("id") String id)
    {
        return Response.status(Status.METHOD_NOT_ALLOWED).build();
    }

    @POST
    @Path("/{id}/tokens")
    public Response refreshAuthentication(@HeaderParam(HttpHeaders.AUTHORIZATION) String authorization, @PathParam("id") String id)
    {
        var start = System.currentTimeMillis();

        var authentication = authenticationClient.authorize(authorization, TokenType.REFRESH, id).get();

        var logMessage = "TotalExecutionTime=%.3f; AuthenticationID=%s; ApplicationID=%s; HttpStatus=%d:%s"
                .formatted((float) (System.currentTimeMillis() - start) / 1000, id, authentication.getApplication().getId(), Status.CREATED.getStatusCode(), Status.CREATED);

        log.info(logMessage);

        return Response.created(URI.create("/security/authentications/%s/tokens".formatted(id))).entity(authentication.getTokens()).build();
    }

    private boolean isBlank(Object o)
    {
        if (o == null)
            return true;
        if (o instanceof String && ((String) o).isBlank())
            return true;

        return false;
    }
}
