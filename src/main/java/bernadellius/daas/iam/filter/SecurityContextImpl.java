package bernadellius.daas.iam.filter;

import java.io.Serializable;
import java.security.Principal;
import java.util.Objects;

import jakarta.ws.rs.core.SecurityContext;

/**
 * <insert here a brief text explaining the main purpose of the type>
 *
 * @since 0.1.0
 */
class SecurityContextImpl implements SecurityContext, Serializable
{
    private static final long serialVersionUID = 1L;

    private final Principal principal;
    private final boolean isSecure;
    private final String authorizationHeader;

    SecurityContextImpl(Principal principal, boolean isSecure, String authorizationHeader)
    {
        this.principal = principal;
        this.isSecure = isSecure;
        this.authorizationHeader = authorizationHeader;
    }

    @Override
    public Principal getUserPrincipal()
    {
        return this.principal;
    }

    @Override
    public boolean isUserInRole(String role)
    {
        // TODO Auto-generated method stub
        return false;
    }

    @Override
    public boolean isSecure()
    {
        return this.isSecure;
    }

    @Override
    public String getAuthenticationScheme()
    {
        if (authorizationHeader == null)
        {
            return null;
        }
        else
        {
            return authorizationHeader.split(" ")[0].trim();
        }
    }

    @Override
    public int hashCode()
    {
        return Objects.hash(authorizationHeader, isSecure, principal);
    }

    @Override
    public boolean equals(Object obj)
    {
        if (this == obj)
            return true;
        if (obj == null)
            return false;
        if (getClass() != obj.getClass())
            return false;
        SecurityContextImpl other = (SecurityContextImpl) obj;
        return Objects.equals(authorizationHeader, other.authorizationHeader) && isSecure == other.isSecure && Objects.equals(principal, other.principal);
    }

    @Override
    public String toString()
    {
        return "SecurityContextImpl [principal=" + principal + ", isSecure=" + isSecure + ", authorizationHeader=" + authorizationHeader + "]";
    }
}
