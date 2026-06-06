package bernadellius.daas.garage.controller;

import java.net.URI;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.UUID;
import java.util.concurrent.ExecutorService;

import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import bernadellius.daas.foundation.web.controller.AbstractController;
import bernadellius.daas.foundation.web.parser.RangeHeaderParser;
import bernadellius.daas.foundation.web.response.ErrorResponse;
import bernadellius.daas.foundation.web.response.InvalidParameter;
import bernadellius.daas.foundation.web.response.InvalidParameterReason;
import bernadellius.daas.garage.client.VehicleClient;
import bernadellius.daas.garage.domain.Vehicle;
import bernadellius.daas.garage.domain.VehicleStatus;
import bernadellius.daas.iam.mixin.SecurityMixin;
import jakarta.annotation.PreDestroy;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.PATCH;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.Response.Status;

/**
 * Vehicle controller.
 *
 * @since 0.1.0
 */
@RolesAllowed("garage.vehicle")
@Path("/api/garage/vehicles")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class VehicleController extends AbstractController implements SecurityMixin
{
    @Inject
    Logger log;

    @Inject
    VehicleClient vehicleClient;

    @ConfigProperty(name = "app.range.max-limit")
    Long rangeMaxLimit;

    @ConfigProperty(name = "app.range.default-offset")
    Long rangeDefaultOffset;

    @ConfigProperty(name = "app.range.default-limit")
    Long rangeDefaultLimit;

    @ConfigProperty(name = "app.workers-pool-size")
    Integer workersPoolSize;

    private ExecutorService executor;

    // TODO: Find out if this is the correct/best way to call executor.shutdown
    @PreDestroy
    public void shutdownExecutorService()
    {
        if (nonNull(executor))
        {
            executor.shutdown();
        }
    }

    @POST
    public Response createVehicle(Vehicle vehicle)
    {
        var now = ZonedDateTime.now();

        var responseStatus = Status.CREATED;
        var invalidParameters = new ArrayList<InvalidParameter>();

        try
        {
            if (isNull(vehicle.getType()))
            {
                invalidParameters.add(new InvalidParameter("type", InvalidParameterReason.NOT_FOUND, "vehicle 'type' cannot be null."));
            }

            if (!invalidParameters.isEmpty())
            {
                if (responseStatus != Status.FORBIDDEN) // FORBIDDEN has preference
                {
                    responseStatus = Status.BAD_REQUEST;
                }

                var error = ErrorResponse
                        .builder()

                        .withId(UUID.randomUUID().toString())
                        .withCode("invalid_parameters")
                        .withStatus(responseStatus.getStatusCode())
                        .withTitle("Invalid or missing parameters")
                        .withInvalidParameters(invalidParameters)
                        .withCreatedAt(now)

                        .build();

                var logMessage = "OperationId=%s; TotalExecutionTime=%.3f; AuthorizationTime=%.3f; ErrorId=%s; Code=%s; HttpStatus=%d:%s; Detail=%s"
                        .formatted(currentMethodName(), (float) (System.currentTimeMillis() - now.toInstant().toEpochMilli() + getAuthorizationTime()) / 1000,
                                (float) getAuthorizationTime() / 1000, error.getId(), error.getCode(), error.getStatus(), error.getTitle(), error.getDetail());

                log.info(logMessage);

                return Response.status(responseStatus).entity(error).build();
            }
            else
            {
                var domain = Vehicle
                        .builder()

                        .from(vehicle) // Copy constructor

                        .withCreatedByApplicationId(getAuthenticatedApplicationId())
                        .withCreatedByUserId(getAuthenticatedUserId())
                        .withCreatedWithTokenId(getAuthenticatedTokenId())

                        .build();

                domain = vehicleClient.create(domain);

                var logMessage = "OperationId=%s; TotalExecutionTime=%.3f; AuthorizationTime=%.3f; VehicleId=%s; Status=%s; Type=%s HttpStatus=%d:%s"
                        .formatted(currentMethodName(), (float) (System.currentTimeMillis() - now.toInstant().toEpochMilli() + getAuthorizationTime()) / 1000,
                                (float) getAuthorizationTime() / 1000, domain.getId(), toLower(domain.getStatus()), toLower(domain.getType()), responseStatus.getStatusCode(),
                                responseStatus);

                log.info(logMessage);

                return Response

                        .status(responseStatus)
                        .header("Location", URI.create("/api/garage/vehicles/" + domain.getId()))
                        .entity(domain)
                        .build();
            }
        }
        catch (Exception e)
        {
            var error = ErrorResponse
                    .builder()
                    .withId(UUID.randomUUID().toString())
                    .withCode("server_error")
                    .withStatus(Status.INTERNAL_SERVER_ERROR.getStatusCode())
                    .withTitle("Internal Server Error")
                    .withDetail(e.getMessage())
                    .withCreatedAt(now)
                    .build();

            var logMessage = "OperationId=%s; TotalExecutionTime=%.3f; AuthorizationTime=%.3f; ErrorId=%s; Code=%s; HttpStatus=%d:%s; Detail=%s"
                    .formatted(currentMethodName(), (float) (System.currentTimeMillis() - now.toInstant().toEpochMilli() + getAuthorizationTime()) / 1000,
                            (float) getAuthorizationTime() / 1000, error.getId(), error.getCode(), error.getStatus(), error.getTitle(), error.getDetail());

            log.error(logMessage, e);

            throw new WebApplicationException(Response.serverError().entity(error).build());
        }
    }

    @GET
    public Response findVehicleByExample(

            @HeaderParam("Range") final String rangeHeader,

            @QueryParam("id") final String id,

            @QueryParam("status") final VehicleStatus status,

            @QueryParam("type") final String type

    )
    {
        var now = ZonedDateTime.now();

        var parsedRange = RangeHeaderParser.parse(rangeHeader, rangeDefaultOffset, rangeDefaultLimit);

        try
        {
            // Make the example domain to use as the find method argument
            var example = Vehicle

                    .builder()
                    .withId(id)
                    .withStatus(status)
                    .withType(type)
                    .build();

            // Count by example with request parameters as filters
            var count = isNull(rangeHeader) ? 0L : vehicleClient.count(example);

            if (nonNull(rangeHeader) && parsedRange.getOffset() + parsedRange.getLimit() > count)
            {
                // TODO: log all given parameters
                var logMessage = "OperationId=%s; TotalExecutionTime=%.3f; AuthorizationTime=%.3f; Range=%d:%d/%d; VehicleId=%s; Status=%s; Type=%s; HttpStatus=%d:%s"
                        .formatted(currentMethodName(), (float) (System.currentTimeMillis() - now.toInstant().toEpochMilli() + getAuthorizationTime()) / 1000,
                                (float) getAuthorizationTime() / 1000, parsedRange.getOffset(), parsedRange.getLimit(), count, id, status, toLower(type),
                                Status.REQUESTED_RANGE_NOT_SATISFIABLE.getStatusCode(), Status.REQUESTED_RANGE_NOT_SATISFIABLE);

                log.info(logMessage);

                return Response.status(Status.REQUESTED_RANGE_NOT_SATISFIABLE).header("Content-Range", "items */%d".formatted(count)).build();
            }
            else if (parsedRange.getLimit() > rangeMaxLimit)
            {
                var error = ErrorResponse
                        .builder()
                        .withId(UUID.randomUUID().toString())
                        .withCode("range_limit_too_big")
                        .withStatus(Status.BAD_REQUEST.getStatusCode())
                        .withTitle("Requested range exceeds service maximum capacity of %d items".formatted(rangeMaxLimit))
                        .withDetail("The request cannot be fulfilled because the range is outside the maximum size limit that the service can support at one time. "
                                + "The requested limit was %d, but accepted values must be between 1 and %d.".formatted(parsedRange.getLimit(), rangeMaxLimit))
                        .withCreatedAt(now)
                        .build();

                var logMessage = "OperationId=%s; TotalExecutionTime=%.3f; AuthorizationTime=%.3f; ErrorId=%s; Code=%s; Title=%s; Detail=%s; HttpStatus=%d:%s"
                        .formatted(currentMethodName(), (float) (System.currentTimeMillis() - now.toInstant().toEpochMilli() + getAuthorizationTime()) / 1000,
                                (float) getAuthorizationTime() / 1000, error.getId(), error.getCode(), error.getTitle(), error.getDetail(), Status.BAD_REQUEST.getStatusCode(),
                                Status.BAD_REQUEST);

                log.info(logMessage);

                return Response.status(Status.BAD_REQUEST).entity(error).build();
            }

            // Find by example with request parameters as filters
            var result = vehicleClient.find(example, parsedRange);

            if (isNull(rangeHeader))
            {
                // TODO: log all given parameters
                var logMessage = "OperationId=%s; TotalExecutionTime=%.3f; AuthorizationTime=%.3f; ResourceCount=%d; VehicleId=%s; Status=%s; Type=%s; HttpStatus=%d:%s"
                        .formatted(currentMethodName(), (float) (System.currentTimeMillis() - now.toInstant().toEpochMilli() + getAuthorizationTime()) / 1000,
                                (float) getAuthorizationTime() / 1000, result.size(), id, status, toLower(type), Status.OK.getStatusCode(), Status.OK);

                log.info(logMessage);

                return Response.ok().entity(result).build();
            }
            else
            {
                // TODO: log all given parameters
                var logMessage = "OperationId=%s; TotalExecutionTime=%.3f; AuthorizationTime=%.3f; Range=%d:%d/%d; ResourceCount=%d; VehicleId=%s; Status=%s; Type=%s; HttpStatus=%d:%s"
                        .formatted(currentMethodName(), (float) (System.currentTimeMillis() - now.toInstant().toEpochMilli() + getAuthorizationTime()) / 1000,
                                (float) getAuthorizationTime() / 1000, parsedRange.getOffset(), parsedRange.getLimit(), count, result.size(), id, status, toLower(type),
                                Status.PARTIAL_CONTENT.getStatusCode(), Status.PARTIAL_CONTENT);

                log.info(logMessage);

                return Response
                        .status(Status.PARTIAL_CONTENT)
                        .header("Content-Range", "items=%d-%d/%d".formatted(parsedRange.getOffset(), parsedRange.getLimit(), count))
                        .entity(result)
                        .build();
            }
        }
        catch (Exception e)
        {
            var error = ErrorResponse
                    .builder()
                    .withId(UUID.randomUUID().toString())
                    .withCode("server_error")
                    .withStatus(Status.INTERNAL_SERVER_ERROR.getStatusCode())
                    .withTitle("Internal Server Error")
                    .withDetail(e.getMessage())
                    .withCreatedAt(now)
                    .build();

            var logMessage = "OperationId=%s; TotalExecutionTime=%.3f; AuthorizationTime=%.3f; VehicleId=%s; Status=%s; Type=%s; ErrorId=%s; Code=%s; HttpStatus=%d:%s; Detail=%s"
                    .formatted(currentMethodName(), (float) (System.currentTimeMillis() - now.toInstant().toEpochMilli() + getAuthorizationTime()) / 1000,
                            (float) getAuthorizationTime() / 1000, id, status, toLower(type), error.getId(), error.getCode(), Status.INTERNAL_SERVER_ERROR.getStatusCode(),
                            Status.INTERNAL_SERVER_ERROR, error.getDetail());

            log.error(logMessage, e);

            throw new WebApplicationException(Response.serverError().entity(error).build());
        }
    }

    @GET
    @Path("/{id}")
    public Response fetchVehicleById(@PathParam("id") String id)
    {
        var now = ZonedDateTime.now();
        try
        {
            var value = vehicleClient.fetch(id);

            if (value.isEmpty())
            {
                var logMessage = "OperationId=%s; TotalExecutionTime=%.3f; AuthorizationTime=%.3f; VehicleId=%s; HttpStatus=%d:%s"
                        .formatted(currentMethodName(), (float) (System.currentTimeMillis() - now.toInstant().toEpochMilli() + getAuthorizationTime()) / 1000,
                                (float) getAuthorizationTime() / 1000, id, Status.NOT_FOUND.getStatusCode(), Status.NOT_FOUND);

                log.info(logMessage);

                return Response.status(Status.NOT_FOUND).build();
            }
            else
            {
                var domain = value.get();

                var logMenssage = "OperationId=%s; TotalExecutionTime=%.3f; AuthorizationTime=%.3f; VehicleId=%s; Status=%s; Type=%s; CreatedAt=%s; HttpStatus=%d:%s"
                        .formatted(currentMethodName(), (float) (System.currentTimeMillis() - now.toInstant().toEpochMilli() + getAuthorizationTime()) / 1000,
                                (float) getAuthorizationTime() / 1000, domain.getId(), domain.getStatus().toString().toLowerCase(), domain.getType().toString().toLowerCase(),
                                domain.getCreatedAt(), Status.OK.getStatusCode(), Status.OK);

                log.info(logMenssage);

                return Response.ok(domain).build();
            }
        }
        catch (Exception e)
        {
            var error = ErrorResponse
                    .builder()
                    .withId(UUID.randomUUID().toString())
                    .withCode("server_error")
                    .withStatus(Status.INTERNAL_SERVER_ERROR.getStatusCode())
                    .withTitle("Internal Server Error")
                    .withDetail(e.getMessage())
                    .withCreatedAt(now)
                    .build();

            var logMessage = "OperationId=%s; TotalExecutionTime=%.3f; AuthorizationTime=%.3f; VehicleId=%s; ErrorId=%s; Code=%s; HttpStatus=%d:%s; Detail=%s"
                    .formatted(currentMethodName(), (float) (System.currentTimeMillis() - now.toInstant().toEpochMilli() + getAuthorizationTime()) / 1000,
                            (float) getAuthorizationTime() / 1000, id, error.getId(), error.getCode(), Status.INTERNAL_SERVER_ERROR.getStatusCode(), Status.INTERNAL_SERVER_ERROR,
                            error.getDetail());

            log.error(logMessage, e);

            throw new WebApplicationException(Response.serverError().entity(error).build());
        }
    }

    @PATCH
    @Path("/{id}")
    public Response patchVehicleById(@PathParam("id") final String id, Vehicle vehicle)
    {
        var now = ZonedDateTime.now();

        try
        {
            var current = vehicleClient.fetch(id);

            if (current.isEmpty())
            {
                var logMessage = "OperationId=%s; TotalExecutionTime=%.3f; AuthorizationTime=%.3f; VehicleId=%s; HttpStatus=%d:%s"
                        .formatted(currentMethodName(), (float) (System.currentTimeMillis() - now.toInstant().toEpochMilli() + getAuthorizationTime()) / 1000,
                                (float) getAuthorizationTime() / 1000, id, Status.NOT_FOUND.getStatusCode(), Status.NOT_FOUND);

                log.info(logMessage);

                return Response.status(Status.NOT_FOUND).build();
            }

            var invalidParameters = new ArrayList<InvalidParameter>();

            if (!invalidParameters.isEmpty())
            {
                var error = ErrorResponse
                        .builder()

                        .withId(UUID.randomUUID().toString())
                        .withCode("invalid_parameters")
                        .withStatus(Status.BAD_REQUEST.getStatusCode())
                        .withTitle("Invalid or missing parameters")
                        .withInvalidParameters(invalidParameters)
                        .withCreatedAt(now)

                        .build();

                var logMessage = "OperationId=%s; TotalExecutionTime=%.3f; AuthorizationTime=%.3f; VehicleId=%s; ErrorId=%s; Code=%s; HttpStatus=%d:%s; Detail=%s"
                        .formatted(currentMethodName(), (float) (System.currentTimeMillis() - now.toInstant().toEpochMilli() + getAuthorizationTime()) / 1000,
                                (float) getAuthorizationTime() / 1000, id, error.getId(), error.getCode(), error.getStatus(), error.getTitle(), error.getDetail());

                log.info(logMessage);

                return Response.status(Status.BAD_REQUEST).entity(error).build();
            }
            else
            {
                var merged = Vehicle

                        .builder()

                        // Take the current one already in storage and merge it with what's new coming
                        // from the request
                        .merge(current.get(), vehicle)

                        // Create* info have to be preserved
                        .withCreatedAt(current.get().getCreatedAt())
                        .withCreatedByApplicationId(current.get().getCreatedByApplicationId())
                        .withCreatedByUserId(current.get().getCreatedByUserId())
                        .withCreatedWithTokenId(current.get().getCreatedWithTokenId())

                        // When and who modified it
                        .withLastModifiedByApplicationId(getAuthenticatedApplicationId())
                        .withLastModifiedByUserId(getAuthenticatedUserId())
                        .withLastModifiedWithTokenId(getAuthenticatedTokenId())

                        .build();

                var domain = vehicleClient.save(merged);

                var logMessage = ("OperationId=%s; TotalExecutionTime=%.3f; AuthorizationTime=%.3f; VehicleId=%s; Status=%s; Type=%s; HttpStatus=%d:%s")
                        .formatted(currentMethodName(), (float) (System.currentTimeMillis() - now.toInstant().toEpochMilli() + getAuthorizationTime()) / 1000,
                                (float) getAuthorizationTime() / 1000, domain.getId(), toLower(domain.getStatus()), toLower(domain.getType()), Status.OK.getStatusCode(),
                                Status.OK);

                log.info(logMessage);

                return Response.ok().entity(domain).build();
            }
        }
        catch (Exception e)
        {
            var error = ErrorResponse
                    .builder()
                    .withId(UUID.randomUUID().toString())
                    .withCode("server_error")
                    .withStatus(Status.INTERNAL_SERVER_ERROR.getStatusCode())
                    .withTitle("Internal Server Error")
                    .withDetail(e.getMessage())
                    .withCreatedAt(now)
                    .build();

            var logMessage = "OperationId=%s; TotalExecutionTime=%.3f; AuthorizationTime=%.3f; VehicleId=%s; ErrorId=%s; Code=%s; HttpStatus=%d:%s; Detail=%s"
                    .formatted(currentMethodName(), (float) (System.currentTimeMillis() - now.toInstant().toEpochMilli() + getAuthorizationTime()) / 1000,
                            (float) getAuthorizationTime() / 1000, id, error.getId(), error.getCode(), Status.INTERNAL_SERVER_ERROR.getStatusCode(), Status.INTERNAL_SERVER_ERROR,
                            error.getDetail());

            log.error(logMessage, e);

            throw new WebApplicationException(Response.serverError().entity(error).build());
        }
    }

    @DELETE
    @Path("/{id}")
    public Response deleteVehicleById(@PathParam("id") String id)
    {
        var now = ZonedDateTime.now();

        try
        {
            var invalidParameters = new ArrayList<InvalidParameter>();

            var vehicle = vehicleClient.fetch(id);

            if (vehicle.isEmpty())
            {
                invalidParameters.add(new InvalidParameter("id", InvalidParameterReason.NOT_FOUND, "vehicle 'id' cannot be found"));
            }

            if (!invalidParameters.isEmpty())
            {
                var error = ErrorResponse
                        .builder()

                        .withId(UUID.randomUUID().toString())
                        .withCode("invalid_parameters")
                        .withStatus(Status.BAD_REQUEST.getStatusCode())
                        .withTitle("Invalid or missing parameters")
                        .withInvalidParameters(invalidParameters)
                        .withCreatedAt(now)

                        .build();

                var logMessage = "OperationId=%s; TotalExecutionTime=%.3f; AuthorizationTime=%.3f; VehicleId=%s; ErrorId=%s; Code=%s; HttpStatus=%d:%s; Detail=%s"
                        .formatted(currentMethodName(), (float) (System.currentTimeMillis() - now.toInstant().toEpochMilli() + getAuthorizationTime()) / 1000,
                                (float) getAuthorizationTime() / 1000, id, error.getId(), error.getCode(), error.getStatus(), error.getTitle(), error.getDetail());

                log.info(logMessage);

                return Response.status(Status.BAD_REQUEST).entity(error).build();
            }
            else
            {
                vehicleClient.delete(id);

                var logMessage = "OperationId=%s; TotalExecutionTime=%.3f; AuthorizationTime=%.3f; VehicleId=%s; HttpStatus=%d:%s"
                        .formatted(currentMethodName(), (float) (System.currentTimeMillis() - now.toInstant().toEpochMilli() + getAuthorizationTime()) / 1000,
                                (float) getAuthorizationTime() / 1000, id, Status.NO_CONTENT.getStatusCode(), Status.NO_CONTENT);

                log.info(logMessage);

                return Response.noContent().build();
            }
        }
        catch (Exception e)
        {
            var error = ErrorResponse
                    .builder()
                    .withId(UUID.randomUUID().toString())
                    .withCode("server_error")
                    .withStatus(Status.INTERNAL_SERVER_ERROR.getStatusCode())
                    .withTitle("Internal Server Error")
                    .withDetail(e.getMessage())
                    .withCreatedAt(now)
                    .build();

            var logMessage = "OperationId=%s; TotalExecutionTime=%.3f; AuthorizationTime=%.3f; VehicleId=%s; ErrorId=%s; Code=%s; HttpStatus=%d:%s; Detail=%s"
                    .formatted(currentMethodName(), (float) (System.currentTimeMillis() - now.toInstant().toEpochMilli() + getAuthorizationTime()) / 1000,
                            (float) getAuthorizationTime() / 1000, id, error.getId(), error.getCode(), Status.INTERNAL_SERVER_ERROR.getStatusCode(), Status.INTERNAL_SERVER_ERROR,
                            error.getDetail());

            log.error(logMessage, e);

            throw new WebApplicationException(Response.serverError().entity(error).build());
        }
    }
}
