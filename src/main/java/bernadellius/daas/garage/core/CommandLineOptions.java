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

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;

import org.apache.commons.cli.CommandLine;
import org.apache.commons.cli.CommandLineParser;
import org.apache.commons.cli.DefaultParser;
import org.apache.commons.cli.Option;
import org.apache.commons.cli.Options;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import bernadellius.daas.foundation.core.ExitCodes;
import bernadellius.daas.foundation.core.RuntimeState;
import io.quarkus.runtime.Quarkus;
import io.quarkus.runtime.ShutdownEvent;
import io.quarkus.runtime.StartupEvent;
import io.quarkus.runtime.annotations.CommandLineArguments;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.inject.Inject;

/**
 * Command Line Options helper class implementation.
 *
 * @author John Doe <jonhdoe@bernadellius.com>
 *
 * @since 0.1.0
 */
@ApplicationScoped
public final class CommandLineOptions
{
    @ConfigProperty(name = "app.runtime.environment")
    String environment;

    @Inject
    Logger log;

    @Inject
    RuntimeState runtimeState;

    @Inject
    @CommandLineArguments
    String[] args;

    private final DateTimeFormatter inputDateFormatter = DateTimeFormatter.ofPattern("yyyyMMdd");
    private final DateTimeFormatter postdateDateTimeFormat = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private static final String OPT_HELP = "h";
    private static final String OPT_HELP_LONG = "help";
    private static final String OPT_HELP_DESCRIPTION = "Show this help";
    private static final String OPT_FILE = "f";
    private static final String OPT_FILE_LONG = "file";
    private static final String OPT_FILE_DESCRIPTION = "Specifies the name pattern of the files to work with";
    private static final String OPT_INST_NUMBER = "I";
    private static final String OPT_INST_NUMBER_LONG = "institution-number";
    private static final String OPT_INST_NUMBER_DESCRIPTION = "Specifies the institution number";
    private static final String OPT_OUTPUT = "o";
    private static final String OPT_OUTPUT_LONG = "output";
    private static final String OPT_OUTPUT_DESCRIPTION = "Specifies a directory path where the output files are written";
    private static final String OPT_DATE = "d";
    private static final String OPT_DATE_LONG = "date";
    private static final String OPT_DATE_DESCRIPTION = "Specifies the minimum date for the 'data de liquidacao' field. Defaults to system date. Place a left minus sign to invert the filter";
    private static final String OPT_ROWS = "r";
    private static final String OPT_ROWS_LONG = "rows";
    private static final String OPT_ROWS_DESCRIPTION = "Specifies the maximum number of rows associated with a given file name";
    private static final String OPT_PERCENTAGE = "p";
    private static final String OPT_PERCENTAGE_LONG = "percentage";
    private static final String OPT_PERCENTAGE_DESCRIPTION = "Specifies the greatest percentage value";
    private static final String OPT_LOCKINTYPE = "T";
    private static final String OPT_LOCKINTYPE_LONG = "lockin-type";
    private static final String OPT_LOCKINTYPE_DESCRIPTION = "Turns on the filter by type of lock in; will pass only type 1 and type 2 will pass those with a due date for the next 30 days";
    private static final String OPT_UNIQUE = "u";
    private static final String OPT_UNIQUE_LONG = "unique";
    private static final String OPT_UNIQUE_DESCRIPTION = "Turns on the filter to ensure uniqueness";
    private static final String OPT_IGNORE_UNIQUE = "L";
    private static final String OPT_IGNORE_UNIQUE_LONG = "ignore-local-uniqueness";
    private static final String OPT_IGNORE_UNIQUE_DESCRIPTION = "Temporarily disable the filter to ensure the uniqueness of already processed files. It will only take effect when the uniqueness filter is enabled";
    private static final String OPT_ZEROED = "z";
    private static final String OPT_ZEROED_REMOVE_LONG = "zeroed-remove";
    private static final String OPT_ZEROED_REMOVE_DESCRIPTION = "Turns on the filter to remove zeroed values";
    private static final String OPT_POSTDATE = "P";
    private static final String OPT_POSTDATE_LONG = "postdate";
    private static final String OPT_POSTDATE_DESCRIPTION = "Specifies the post date to use with the files";
    private static final String OPT_VERSION = "V";
    private static final String OPT_VERSION_LONG = "version";
    private static final String OPT_VERSION_DESCRIPTION = "Show version number and quit";

    private final AtomicBoolean active = new AtomicBoolean(false);
    private CommandLine cmd;

    private Boolean help;
    private String institutionNumber;
    private String[] files;
    private String output;
    private String date;
    private boolean dateOrdering;
    private Long rows;
    private Float percentage;
    private LocalDate lockinTypeDate;
    private Boolean unique;
    private Boolean ignoreLocalUniqueness;
    private Boolean zeroedRemove;
    private Boolean postdate;
    private LocalDateTime postdateDateTime;
    private Boolean version;

    public static void printHelp(final Boolean showAllOptions)
    {
        if (!showAllOptions)
        {
            System.err.println("Usage: garage-api -f <files> [options]\nTry -h to show all options.");
        }
        else
        {
            System.err.println("App options:");
            System.err.println("-%s,  --%s\t\t\t\t%s".formatted(OPT_HELP, OPT_HELP_LONG, OPT_HELP_DESCRIPTION));
            System.err.println("-%s,  --%s\t\t<number>\t%s".formatted(OPT_INST_NUMBER, OPT_INST_NUMBER_LONG, OPT_INST_NUMBER_DESCRIPTION));
            System.err.println("-%s,  --%s\t\t<files>\t\t%s".formatted(OPT_FILE, OPT_FILE_LONG, OPT_FILE_DESCRIPTION));
            System.err.println("-%s,  --%s\t\t<path>\t\t%s".formatted(OPT_OUTPUT, OPT_OUTPUT_LONG, OPT_OUTPUT_DESCRIPTION));
            System.err.println("-%s,  --%s\t\t<yyyyMMdd>\t%s".formatted(OPT_DATE, OPT_DATE_LONG, OPT_DATE_DESCRIPTION));
            System.err.println("-%s,  --%s\t\t<number>\t%s".formatted(OPT_ROWS, OPT_ROWS_LONG, OPT_ROWS_DESCRIPTION));
            System.err.println("-%s,  --%s\t<number>\t%s".formatted(OPT_PERCENTAGE, OPT_PERCENTAGE_LONG, OPT_PERCENTAGE_DESCRIPTION));
            System.err.println("-%s,  --%s\t\t<yyyyMMdd>\t%s".formatted(OPT_LOCKINTYPE, OPT_LOCKINTYPE_LONG, OPT_LOCKINTYPE_DESCRIPTION));
            System.err.println("-%s,  --%s\t\t\t\t%s".formatted(OPT_UNIQUE, OPT_UNIQUE_LONG, OPT_UNIQUE_DESCRIPTION));
            System.err.println("-%s,  --%s\t\t\t\t%s".formatted(OPT_IGNORE_UNIQUE, OPT_IGNORE_UNIQUE_LONG, OPT_IGNORE_UNIQUE_DESCRIPTION));
            System.err.println("-%s,  --%s\t\t\t\t%s".formatted(OPT_VERSION, OPT_VERSION_LONG, OPT_VERSION_DESCRIPTION));
            System.err.println("-%s,  --%s\t\t\t\t%s".formatted(OPT_ZEROED, OPT_ZEROED_REMOVE_LONG, OPT_ZEROED_REMOVE_DESCRIPTION));
            System.err.println("-%s,  --%s\t\t<yyyyMMddHH24mmss>%s".formatted(OPT_POSTDATE, OPT_POSTDATE_LONG, OPT_POSTDATE_DESCRIPTION));
        }
    }

    void onStart(@Observes final StartupEvent event)
    {
        if (runtimeState.isAbortRequested())
        {
            return;
        }

        log.info("CommandLineOptions is starting...");

        try
        {
            parseCommandLine(args); // Parses and validates options on command line

            active.set(true);
        }
        catch (final Exception e)
        {
            log.error("Unable to parse command line options. Will prompt the application to abort startup...\n", e);

            runtimeState.requestAbort().setExitCode(ExitCodes.USAGE_ERROR);

            Quarkus.asyncExit(runtimeState.getExitCode().code());
        }
    }

    void onStop(@Observes final ShutdownEvent event)
    {
        if (active.get())
        {
            log.warn("CommandLineOptions is stopping...");
            active.set(false);
        }
    }

    public String getEnvironment()
    {
        return environment;
    }

    public boolean isActive()
    {
        return active.get();
    }

    public Boolean getHelp()
    {
        return help;
    }

    public String getInstitutionNumber()
    {
        return institutionNumber;
    }

    public List<String> getFiles()
    {
        return Objects.isNull(files) ? Collections.emptyList() : Collections.unmodifiableList(Arrays.asList(files));
    }

    public String getOutput()
    {
        return output;
    }

    public boolean hasDate()
    {
        return Objects.nonNull(date);
    }

    public String getDate()
    {
        return date;
    }

    public boolean hasDateOrdering()
    {
        return dateOrdering;
    }

    public boolean hasRows()
    {
        return Objects.nonNull(rows);
    }

    public Long getRows()
    {
        return rows;
    }

    public boolean hasPercentage()
    {
        return Objects.nonNull(percentage);
    }

    public Float getPercentage()
    {
        return percentage;
    }

    public Boolean hasLockinType()
    {
        return Objects.nonNull(lockinTypeDate);
    }

    public LocalDate getLockinTypeDate()
    {
        return lockinTypeDate;
    }

    public Boolean hasUnique()
    {
        return unique;
    }

    public Boolean hasIgnoreLocalUniqueness()
    {
        return ignoreLocalUniqueness;
    }

    public Boolean hasZeroedRemove()
    {
        return zeroedRemove;
    }

    public Boolean hasPostdate()
    {
        return postdate;
    }

    public LocalDateTime getPostdate()
    {
        return postdateDateTime;
    }

    public boolean isVersion()
    {
        return version;
    }

    private void parseCommandLine(final String[] args) throws IllegalArgumentException
    {
        // Initializes set of available options
        final Options options = new Options()
                .addOption(Option.builder(OPT_HELP).longOpt(OPT_HELP_LONG).desc(OPT_HELP_DESCRIPTION).hasArg(false).get())
                .addOption(Option.builder(OPT_INST_NUMBER).longOpt(OPT_INST_NUMBER_LONG).desc(OPT_INST_NUMBER_DESCRIPTION).hasArg(true).get())
                .addOption(Option.builder(OPT_FILE).longOpt(OPT_FILE_LONG).desc(OPT_FILE_DESCRIPTION).hasArg(true).hasArgs().get())
                .addOption(Option.builder(OPT_OUTPUT).longOpt(OPT_OUTPUT_LONG).desc(OPT_OUTPUT_DESCRIPTION).hasArg(true).get())
                .addOption(Option.builder(OPT_DATE).longOpt(OPT_DATE_LONG).desc(OPT_DATE_DESCRIPTION).hasArg(true).optionalArg(true).get())
                .addOption(Option.builder(OPT_ROWS).longOpt(OPT_ROWS_LONG).desc(OPT_ROWS_DESCRIPTION).hasArg(true).get())
                .addOption(Option.builder(OPT_PERCENTAGE).longOpt(OPT_PERCENTAGE_LONG).desc(OPT_PERCENTAGE_DESCRIPTION).hasArg(true).get())
                .addOption(Option.builder(OPT_LOCKINTYPE).longOpt(OPT_LOCKINTYPE_LONG).desc(OPT_LOCKINTYPE_DESCRIPTION).hasArg(true).optionalArg(true).get())
                .addOption(Option.builder(OPT_IGNORE_UNIQUE).longOpt(OPT_IGNORE_UNIQUE_LONG).desc(OPT_IGNORE_UNIQUE_DESCRIPTION).hasArg(false).get())
                .addOption(Option.builder(OPT_UNIQUE).longOpt(OPT_UNIQUE_LONG).desc(OPT_UNIQUE_DESCRIPTION).hasArg(false).get())
                .addOption(Option.builder(OPT_ZEROED).longOpt(OPT_ZEROED_REMOVE_LONG).desc(OPT_ZEROED_REMOVE_DESCRIPTION).hasArg(false).get())
                .addOption(Option.builder(OPT_POSTDATE).longOpt(OPT_POSTDATE_LONG).desc(OPT_POSTDATE_DESCRIPTION).hasArg(true).optionalArg(true).get())
                .addOption(Option.builder(OPT_VERSION).longOpt(OPT_VERSION_LONG).desc(OPT_VERSION_DESCRIPTION).hasArg(false).get());

        // Parses options based on initialized options
        try
        {
            final CommandLineParser parser = new DefaultParser();
            cmd = parser.parse(options, args);
        }
        catch (final Exception e)
        {
            throw new IllegalArgumentException(e.getMessage());
        }

        // Initializes internal state
        help = cmd.hasOption(OPT_HELP);
        institutionNumber = cmd.getOptionValue(OPT_INST_NUMBER);
        files = cmd.getOptionValues(OPT_FILE);
        output = cmd.getOptionValue(OPT_OUTPUT);
        date = getDateOptionValue(OPT_DATE);
        dateOrdering = getDateOrdering(OPT_DATE);
        rows = getLongOptionValue(OPT_ROWS);
        percentage = getFloatOptionValue(OPT_PERCENTAGE);
        lockinTypeDate = getLockinTypeOptionValue(OPT_LOCKINTYPE);
        unique = cmd.hasOption(OPT_UNIQUE);
        ignoreLocalUniqueness = cmd.hasOption(OPT_IGNORE_UNIQUE);
        zeroedRemove = cmd.hasOption(OPT_ZEROED);
        postdate = cmd.hasOption(OPT_POSTDATE);
        postdateDateTime = getPostdateOptionValeu(OPT_POSTDATE);
        version = cmd.hasOption(OPT_VERSION);
    }

    private LocalDateTime getPostdateOptionValeu(final String opt)
    {
        if (!cmd.hasOption(opt) || Objects.isNull(cmd.getOptionValue(opt)))
            return null;

        try
        {
            return LocalDateTime.parse(cmd.getOptionValue(opt), postdateDateTimeFormat);
        }
        catch (final DateTimeParseException ignore)
        {
            throw new IllegalArgumentException("Invalid postdate: -%s %s".formatted(opt, cmd.getOptionValue(opt)));
        }
    }

    private boolean getDateOrdering(final String opt)
    {
        if (!cmd.hasOption(opt))
            return false;
        else if (Objects.isNull(cmd.getOptionValue(opt)))
            return false;

        return cmd.getOptionValue(opt).startsWith("-");
    }

    private String getDateOptionValue(final String opt)
    {
        if (!cmd.hasOption(opt))
            return null;
        else if (Objects.isNull(cmd.getOptionValue(opt)))
            return LocalDate.now().format(inputDateFormatter);

        // Validate input date
        try
        {
            final boolean hasOrdering = cmd.getOptionValue(opt).startsWith("-");
            final String value = hasOrdering ? cmd.getOptionValue(opt).substring(1) : cmd.getOptionValue(opt);
            final LocalDate date = LocalDate.parse(value, inputDateFormatter);
            return inputDateFormatter.format(date);
        }
        catch (final DateTimeException e)
        {
            throw new IllegalArgumentException("Invalid date: -%s %s".formatted(opt, cmd.getOptionValue(opt)));
        }
    }

    private Long getLongOptionValue(final String opt)
    {
        if (Objects.isNull(cmd.getOptionValue(opt)))
            return null;

        try
        {
            final Long number = Long.parseLong(cmd.getOptionValue(opt));

            if (number <= 0L)
                throw new IllegalArgumentException("Must be number greater than zero: -%s %s".formatted(opt, cmd.getOptionValue(opt)));

            return number;
        }
        catch (final NumberFormatException e)
        {
            throw new IllegalArgumentException("Invalid number: -%s %s".formatted(opt, cmd.getOptionValue(opt)));
        }
    }

    private Float getFloatOptionValue(final String opt)
    {
        if (Objects.isNull(cmd.getOptionValue(opt)))
            return null;

        try
        {
            final Float number = Float.parseFloat(cmd.getOptionValue(opt));

            if (number <= 0L)
                throw new IllegalArgumentException("Must be number greater than zero: -%s %s".formatted(opt, cmd.getOptionValue(opt)));

            return number;
        }
        catch (final NumberFormatException e)
        {
            throw new IllegalArgumentException("Invalid number: -%s %s".formatted(opt, cmd.getOptionValue(opt)));
        }
    }

    private LocalDate getLockinTypeOptionValue(final String opt)
    {
        if (!cmd.hasOption(opt))
            return null;
        else if (Objects.isNull(cmd.getOptionValue(opt)))
            return LocalDate.now().plusDays(30); // Will use default date (now+30 days)

        // Validate input date
        try
        {
            LocalDate ltDate;
            final String value = cmd.getOptionValue(opt).toUpperCase();
            if (value.endsWith("D"))
            {
                ltDate = LocalDate.now().plusDays(Long.valueOf(value.substring(0, value.lastIndexOf("D"))));
            }
            else
            {
                ltDate = LocalDate.parse(value, inputDateFormatter);
            }
            return ltDate;
        }
        catch (final Exception e)
        {
            throw new IllegalArgumentException("Invalid lockin type date: -%s %s".formatted(opt, cmd.getOptionValue(opt)));
        }
    }
}
