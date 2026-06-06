package bernadellius.daas.iam.mixin;

import static java.util.Objects.nonNull;

import java.util.Optional;

import bernadellius.daas.foundation.thread.ThreadInfo;
import bernadellius.daas.iam.domain.ApplicationPermissionStatus;
import bernadellius.daas.iam.domain.Authentication;
import bernadellius.daas.iam.domain.PermissionStatus;
import bernadellius.daas.iam.domain.TokenStatus;
import bernadellius.daas.iam.domain.TokenType;
import bernadellius.daas.iam.domain.UserPermissionStatus;
import bernadellius.daas.iam.filter.BearerTokenFilter;
import bernadellius.daas.iam.filter.IamPrincipal;
import jakarta.ws.rs.core.SecurityContext;

/**
 * Security mixin.
 *
 * @since 0.1.0
 */
public interface SecurityMixin
{
    SecurityContext getSecurityContext();

    default long getAuthorizationTime()
    {
        var time = (long) ThreadInfo.current().get(BearerTokenFilter.THREAD_INFO_AUTHORIZATION_TIME);
        return time;
    }

    default Optional<Authentication> getCurrentAuthentication()
    {
        Authentication authentication = null;
        var securityContext = getSecurityContext();
        if (nonNull(securityContext))
        {
            var principal = securityContext.getUserPrincipal();
            if (principal instanceof IamPrincipal)
            {
                authentication = ((IamPrincipal) principal).getAuthentication();
            }
        }

        return Optional.ofNullable(authentication);
    }

    default String getAuthenticatedApplicationId()
    {
        return getCurrentAuthentication().map(auth -> auth.getApplication().getId()).orElse(null);
    }

    default String getAuthenticatedUserId()
    {
        return getCurrentAuthentication().filter(auth -> nonNull(auth.getUser())).map(auth -> auth.getUser().getId()).orElse(null);
    }

    // FIXME: There is a chance that this algorithm could fail if the way authentication is done today changes. To be more precise, we should look for
    // the token ID inside the bearer sent by the caller.
    default String getAuthenticatedTokenId()
    {
        if (getCurrentAuthentication().isPresent())
        {
            var id = getCurrentAuthentication()
                    .get()
                    .getTokens()
                    .stream()
                    .filter(token -> token.getType() == TokenType.ACCESS && token.getStatus() == TokenStatus.ACTIVE)
                    .map(token -> token.getId())
                    .findFirst()
                    .orElse(null);

            return id;
        }

        return null;
    }

    default boolean hasApplicationPermission(String name)
    {
        if (getCurrentAuthentication().isPresent())
        {
            var permissions = getCurrentAuthentication().get().getApplication().getPermissions();
            for (var ap : permissions)
            {
                if (ap.getStatus() == ApplicationPermissionStatus.ACTIVE && ap.getPermission().getName().equalsIgnoreCase(name)
                        && ap.getPermission().getStatus() == PermissionStatus.ACTIVE)
                {
                    return true;
                }
            }
        }

        return false;
    }

    default boolean hasUserPermission(String name)
    {
        if (getCurrentAuthentication().isPresent() && nonNull(getCurrentAuthentication().get().getUser()))
        {
            var permissions = getCurrentAuthentication().get().getUser().getPermissions();
            for (var up : permissions)
            {
                if (up.getStatus() == UserPermissionStatus.ACTIVE && up.getPermission().getName().equalsIgnoreCase(name)
                        && up.getPermission().getStatus() == PermissionStatus.ACTIVE)
                {
                    return true;
                }
            }
        }

        return false;
    }
}
