/*
 * Copyright (c) 2023-2025 Bernadellius, Inc. or its affiliates.,
 *
 * All rights reserved
 *
 * This file is a confidential property of Bernadellius or its affiliates.
 * No part thereof may be copied, reproduced, printed
 * or transmitted by any means without express written permission
 * of a legal representative of Bernadellius or its affiliates.
 *
 * Todos os direitos reservados
 *
 * Este arquivo e uma propriedade confidencial da Bernadellius ou seus afiliados.
 * Nenhuma parte do mesmo pode ser copiado, reproduzido, impresso
 * ou transmitido por qualquer meio sem autorizacao expressa e por escrito
 * de um representante legal da Bernadellius ou seus afiliados.
 *
 */

package bernadellius.daas.udal.sql;

import static java.util.Objects.nonNull;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.chrono.ChronoPeriod;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

import org.apache.tomcat.jdbc.pool.DataSource;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import bernadellius.daas.foundation.core.ExitCodes;
import bernadellius.daas.foundation.core.RuntimeState;
import bernadellius.daas.foundation.sql.AbstractConnectionPool;
import bernadellius.daas.foundation.sql.ConnectionPool;
import bernadellius.daas.garage.core.CommandLineOptions;
import io.quarkus.runtime.Quarkus;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

/**
 * Concrete implementation of {@link ConnectionPool} for JDBC data sources.
 *
 * @since 0.1.0
 */
@Singleton
public class JdbcConnectionPool extends AbstractConnectionPool
{
    @Inject
    Logger log;

    @Inject
    CommandLineOptions cmd;

    @Inject
    RuntimeState runtimeState;

    @ConfigProperty(name = "app.datasource.driver")
    String driver;

    @ConfigProperty(name = "app.datasource.url")
    String url;

    @ConfigProperty(name = "app.datasource.username")
    String username;

    @ConfigProperty(name = "app.datasource.password")
    String password;

    @ConfigProperty(name = "app.datasource.pool.min", defaultValue = "2")
    Integer min;

    @ConfigProperty(name = "app.datasource.pool.max", defaultValue = "10")
    Integer max;

    @ConfigProperty(name = "app.datasource.pool.initial-size", defaultValue = "2")
    Integer initialSize;

    @ConfigProperty(name = "app.datasource.pool.max-wait", defaultValue = "2800")
    Integer maxWait;

    @ConfigProperty(name = "app.datasource.pool.auto-commit", defaultValue = "false")
    Boolean autoCommit;

    @ConfigProperty(name = "app.datasource.pool.isolation-level", defaultValue = "2") // TRANSACTION_READ_COMMITTED
    Integer isolationLevel;

    @ConfigProperty(name = "app.datasource.pool.test-on-borrow", defaultValue = "true")
    Boolean testOnBorrow;

    @ConfigProperty(name = "app.datasource.pool.test-on-return", defaultValue = "false")
    Boolean testOnReturn;

    @ConfigProperty(name = "app.datasource.pool.test-while-idle", defaultValue = "false")
    Boolean testWhileIdle;

    @ConfigProperty(name = "app.datasource.pool.validation-query", defaultValue = "SELECT 1 FROM DUAL")
    String validationQuery;

    @ConfigProperty(name = "app.datasource.pool.validation-interval", defaultValue = "30000")
    Long validationInterval;

    @ConfigProperty(name = "app.datasource.pool.time-between-eviction-runs", defaultValue = "15000")
    Integer timeBetweenEvictionRuns;

    @ConfigProperty(name = "app.datasource.pool.remove-abandoned", defaultValue = "true")
    Boolean removeAbandoned;

    @ConfigProperty(name = "app.datasource.pool.remove-abandoned-timeout", defaultValue = "60000")
    Integer removeAbandonedTimeout;

    @ConfigProperty(name = "app.datasource.pool.min-evictable-idle-time", defaultValue = "60000")
    Integer minEvictableIdleTime;

    @ConfigProperty(name = "app.datasource.pool.query-timeout", defaultValue = "0")
    Long queryTimeout;

    @ConfigProperty(name = "app.datasource.pool.list-cache-enabled", defaultValue = "false")
    Boolean listCacheEnabled;

    @ConfigProperty(name = "app.datasource.connection.client-info.enabled")
    Boolean clientInfoEnabled;

    @ConfigProperty(name = "app.datasource.connection.client-info.application-name")
    String applicationName;

    @ConfigProperty(name = "app.datasource.connection.client-info.client-user")
    String clientUser;

    @ConfigProperty(name = "app.datasource.connection.client-info.client-hostname")
    String clientHostname;

    @ConfigProperty(name = "app.datasource.connection.acquisition-attempts", defaultValue = "3")
    Integer connectionAcquisitionAttempts;

    @ConfigProperty(name = "app.datasource.connection.acquisition-attempt-delay", defaultValue = "10")
    Long connectionAcquisitionAttemptDelay;

    @ConfigProperty(name = "app.datasource.jmx-enabled", defaultValue = "false")
    Boolean jmxEnabled;

    private DataSource dataSource = null;

    @Override
    public void initialize()
    {
        if (runtimeState.isAbortRequested())
        {
            return;
        }

        dataSource = new DataSource();

        dataSource.setUrl(url);
        dataSource.setDriverClassName(driver);
        dataSource.setUsername(username);
        dataSource.setPassword(password);
        dataSource.setMinIdle(min);
        dataSource.setInitialSize(initialSize);
        dataSource.setMaxActive(max);
        dataSource.setMaxIdle(min);
        dataSource.setMaxWait(maxWait);
        dataSource.setDefaultAutoCommit(autoCommit);
        dataSource.setDefaultTransactionIsolation(isolationLevel);
        dataSource.setTestOnBorrow(testOnBorrow);
        dataSource.setTestOnReturn(testOnReturn);
        dataSource.setTestWhileIdle(testWhileIdle);
        dataSource.setValidationQuery(validationQuery);
        dataSource.setValidationInterval(validationInterval);
        dataSource.setTimeBetweenEvictionRunsMillis(timeBetweenEvictionRuns);
        dataSource.setRemoveAbandoned(removeAbandoned);
        dataSource.setRemoveAbandonedTimeout((int) TimeUnit.MILLISECONDS.toSeconds(removeAbandonedTimeout));
        dataSource.setMinEvictableIdleTimeMillis(minEvictableIdleTime);
        dataSource.setJmxEnabled(jmxEnabled);
        dataSource.setJdbcInterceptors("ConnectionState;StatementFinalizer");

        if (Objects.isNull(clientHostname))
        {
            try
            {
                clientHostname = InetAddress.getLocalHost().getHostName();
            }
            catch (final UnknownHostException e)
            {
                // do nothing
            }
        }

        try
        {
            // Self initialization; works as fast fail
            dataSource.getConnection().close();
        }
        catch (final SQLException sqle)
        {
            try
            {
                dataSource.close();
                dataSource = null;
            }
            catch (final Exception e)
            {
                log.error("Could not close the connection pool after activation abort; there can be leaks...", e);
            }

            log.error("Could not open the connection pool. Will prompt the application to abort startup...\n", sqle);

            runtimeState.requestAbort().setExitCode(ExitCodes.SERVICE_UNAVAILABLE);

            Quarkus.asyncExit(runtimeState.getExitCode().code());
        }
    }

    @Override
    public void shutdown(ChronoPeriod grace)
    {
        if (active.get())
        {
            try
            {
                if (dataSource != null)
                {
                    dataSource.close();
                }
            }
            catch (final Exception e)
            {
                log.warn("JdbcConnectionPool fail; could not close the connection pool evenly", e);
            }
        }
    }

    @Override
    public Connection acquire() throws SQLException
    {
        for (int i = 0; i < connectionAcquisitionAttempts; i++)
        {
            try
            {
                final Connection conn = dataSource.getConnection();

                if (clientInfoEnabled)
                {
                    if (Objects.nonNull(applicationName))
                        conn.setClientInfo("ApplicationName", applicationName);

                    if (Objects.nonNull(clientUser))
                        conn.setClientInfo("ClientUser", clientUser);

                    if (Objects.nonNull(clientHostname))
                        conn.setClientInfo("ClientHostname", clientHostname);
                }

                return conn;
            }
            catch (final SQLException e)
            {
                // Calculate the length of time to sleep
                long minLen = Math.max(0, connectionAcquisitionAttemptDelay / 2); // Min can be half the delay duration
                long maxLen = connectionAcquisitionAttemptDelay * 2 + 1; // Max can be double the delay duration
                int randomLen = ThreadLocalRandom.current().nextInt((int) minLen, (int) maxLen);
                long lengthToSleep = TimeUnit.SECONDS.toMillis(randomLen);

                log.warnf("Gonna sleep for %dms wainting for a connection from the pool...", lengthToSleep);

                try
                {
                    Thread.sleep(lengthToSleep);
                }
                catch (final InterruptedException ie)
                {
                    log.warnf("Got interrupted trying to acquire a connection; %s", e.getMessage());
                }
            }
        }

        throw new SQLException(String.format("Could not acquire a connection after %d attempts\n", connectionAcquisitionAttempts));
    }

    @Override
    public Optional<Connection> tryAcquire()
    {
        try
        {
            return Optional.of(acquire());
        }
        catch (SQLException e)
        {
            return Optional.empty();
        }
    }

    @Override
    public void discard(Connection conn, Statement stmt, ResultSet rs)
    {
        try
        {
            if (nonNull(rs))
                rs.close();
        }
        catch (final Exception e)
        { // do nothing
            log.error("Shouldn't happen when closing the result set", e);
        }
        try
        {
            if (nonNull(stmt))
                stmt.close();
        }
        catch (final Exception e)
        { // do nothing
            log.error("Shouldn't happen when closing the statement", e);
        }
        try
        {
            if (nonNull(conn))
                conn.close();
        }
        catch (final Exception e)
        { // do nothing
            log.error("Shouldn't happen when closing the connection", e);
        }
    }
}
