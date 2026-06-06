package bernadellius.daas.iam.filter;

import java.io.Serializable;
import java.security.Principal;
import java.util.Objects;

import bernadellius.daas.iam.domain.Authentication;

/**
 * Implementation for the {@link Principal} using {@link Authentication} as underling source.
 *
 * @since 0.1.0
 */
public class IamPrincipal implements Principal, Serializable
{
    private static final long serialVersionUID = 1L;

    private final Authentication authentication;

    public IamPrincipal(Authentication authentication)
    {
        super();
        this.authentication = authentication;
    }

    @Override
    public String getName()
    {
        return authentication.getApplication().getName();
    }

    @Override
    public int hashCode()
    {
        return Objects.hash(authentication);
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
        IamPrincipal other = (IamPrincipal) obj;
        return Objects.equals(authentication, other.authentication);
    }

    @Override
    public String toString()
    {
        return "PrincipalImpl [authentication=" + authentication + "]";
    }

    public Authentication getAuthentication()
    {
        return this.authentication;
    }
}
