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

package bernadellius.daas.garage.core;

import org.jboss.logging.Logger;

import bernadellius.daas.foundation.core.AppInfo;
import bernadellius.daas.foundation.core.RuntimeState;
import io.quarkus.runtime.Quarkus;
import io.quarkus.runtime.QuarkusApplication;
import io.quarkus.runtime.annotations.QuarkusMain;
import jakarta.inject.Inject;

/**
 * Main application class.
 *
 * @author John Doe <jonhdoe@bernadellius.com>
 *
 * @since 0.1.0
 */
@QuarkusMain
public class Main implements QuarkusApplication
{
    @Inject
    Logger log;

    @Inject
    AppInfo appInfo;

    @Inject
    RuntimeState runtimeState;

    @Inject
    CommandLineOptions cmd;

    @Override
    public int run(final String... args) throws Exception
    {
        final long startTime = System.currentTimeMillis();

        log.infof("%s release %s", appInfo.getTitle(), appInfo.getVersion());
        log.warnf("%s", appInfo.getCopyright());

        if (!this.runtimeState.isAbortRequested())
        {
            log.info("All dependencies started successfully! The application is up and running...");

            // Will block until the Application is shut down
            Quarkus.waitForExit();
        }
        else
        {
            log.warn("The application could not be started correctly and was stopped on startup!");
        }

        if (!this.runtimeState.isAbortRequested())
        {
            log.infof("All dependencies have been turned off... goodbye with an exit code %d (%s)", runtimeState.getExitCode().code(), runtimeState.getExitCode().toString());
        }
        else
        {
            log.warnf("Application being aborted with exit code %d (%s)", runtimeState.getExitCode().code(), runtimeState.getExitCode().toString());
        }

        log.infof("This run took %3.3fs", (float) (System.currentTimeMillis() - startTime) / 1000);

        return this.runtimeState.getExitCode().code();
    }
}
