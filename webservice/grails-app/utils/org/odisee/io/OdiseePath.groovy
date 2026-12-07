/*
 * Odisee(R)
 *
 * Copyright (C) 2011-2015 art of coding UG, http://www.art-of-coding.eu
 * Copyright (C) 2005-2010 Informationssysteme Ralf Bensmann, http://www.bensmann.com
 *
 * Alle Rechte vorbehalten. Nutzung unterliegt Lizenzbedingungen.
 * All rights reserved. Use is subject to license terms.
 *
 * rbe, 02.09.14 08:21
 */
package org.odisee.io

import groovy.util.logging.Log
import org.odisee.api.OdiseeException
import org.odisee.shared.OdiseeConstant

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * Odisee's paths, built from environment variables.
 */
@Singleton
@Log
class OdiseePath {

    /**
     * Profile?
     */
    public static final Boolean ODISEE_PROFILE = Boolean.valueOf(System.getenv(OdiseeConstant.S_ODISEE_PROFILE) ?: OdiseeConstant.S_FALSE)

    /**
     * Debug?
     */
    public static final Boolean ODISEE_DEBUG = Boolean.valueOf(System.getenv(OdiseeConstant.S_ODISEE_DEBUG) ?: OdiseeConstant.S_FALSE)

    /**
     * Home: installation path of OpenOffice.
     */
    public static final String OOO_HOME = System.getenv('OOO_HOME')

    /**
     * Java Home.
     */
    public static final Path JAVA_HOME = Path.of(System.getProperty('java.home'))

    /**
     * Base directory for Odisee.
     */
    public static Path ODISEE_HOME

    /**
     * Variable data directory for Odisee.
     */
    public static Path ODISEE_VAR
    public static Path ODISEE_USER
    public static Path ODISEE_TMP

    /**
     * Deployment directory for Odisee, contains additional files.
     */
    public static Path ODISEE_DEPLOY

    public static final String S_ETC_ODIINST = "etc/odiinst";

    /**
     * The data folder that OrgMe gives a subsystem (rule 12 of rbe/orgme-contract).
     */
    public static final String S_ORGME_SUBSYSTEM_DIR = 'ORGME_SUBSYSTEM_DIR'

    /**
     * {@code ORGME_SUBSYSTEM_DIR}, or {@code null} when Odisee runs on its own.
     * The environment wins over the system property of the same name.
     */
    public static final Path ORGME_SUBSYSTEM_DIR = subsystemDir(System.getenv(S_ORGME_SUBSYSTEM_DIR), System.getProperty(S_ORGME_SUBSYSTEM_DIR))

    static Path subsystemDir(String envValue, String systemProperty) {
        String value = envValue?.trim() ?: systemProperty?.trim()
        value ? Paths.get(value).toAbsolutePath().normalize() : null
    }

    /**
     * Environment wins and is absolute. A missing or blank value is an {@link OdiseeException}.
     * Do not call {@code Path.of} on null.
     */
    static Path resolveHome(String envValue, String systemProperty) {
        String env = envValue == null ? null : envValue.trim()
        if (env) {
            return Paths.get(env).toAbsolutePath()
        }
        String prop = systemProperty == null ? null : systemProperty.trim()
        if (!prop) {
            throw new OdiseeException('ODISEE_HOME not set')
        }
        return Paths.get(prop)
    }

    static {
        // ODISEE_HOME
        ODISEE_HOME = resolveHome(System.getenv(OdiseeConstant.S_ODISEE_HOME), System.getProperty(OdiseeConstant.S_ODISEE_HOME))
        if (ORGME_SUBSYSTEM_DIR != null) {
            useSubsystemDir(ORGME_SUBSYSTEM_DIR)
        } else {
            useHomeLayout()
        }
    }

    /**
     * On its own, {@code var}, {@code var/tmp}, and {@code var/deploy} are under {@code ODISEE_HOME}, unless their variables say otherwise.
     */
    static void useHomeLayout() {
        // ODISEE_DEPLOY
        String envOdiseeDeploy = System.getenv(OdiseeConstant.S_ODISEE_DEPLOY)
        if (envOdiseeDeploy) {
            ODISEE_DEPLOY = Paths.get(envOdiseeDeploy).toAbsolutePath()
        } else {
            ODISEE_DEPLOY = ODISEE_HOME.resolve(OdiseeConstant.S_VAR_DEPLOY).toAbsolutePath()
        }
        Files.createDirectories(ODISEE_DEPLOY)
        // ODISEE_VAR
        String envOdiseeVar = System.getenv(OdiseeConstant.S_ODISEE_VAR)
        if (envOdiseeVar) {
            ODISEE_VAR = Paths.get(envOdiseeVar).toAbsolutePath()
        } else {
            ODISEE_VAR = ODISEE_HOME.resolve(OdiseeConstant.S_VAR).toAbsolutePath()
        }
        Files.createDirectories(ODISEE_VAR)
        // ODISEE_USER -> var
        String envOdiseeUser = System.getenv(OdiseeConstant.S_ODISEE_VAR)
        if (envOdiseeUser) {
            ODISEE_USER = Paths.get(envOdiseeUser).toAbsolutePath()
        } else {
            ODISEE_USER = ODISEE_VAR.toAbsolutePath()
        }
        // ODISEE_TMP
        String envOdiseeTmp = System.getenv(OdiseeConstant.S_ODISEE_TMP)
        if (envOdiseeTmp) {
            ODISEE_TMP = Paths.get(envOdiseeTmp).toAbsolutePath()
        } else {
            ODISEE_TMP = ODISEE_HOME.resolve(OdiseeConstant.S_VAR_TMP).toAbsolutePath()
        }
        Files.createDirectories(ODISEE_TMP)
    }

    /**
     * Under OrgMe every data file is in the data folder: {@code var} is that folder, with {@code tmp} and {@code deploy} in it.
     * {@code ODISEE_HOME} keeps the program and {@code etc}.
     */
    static void useSubsystemDir(Path dir) {
        ODISEE_VAR = dir
        ODISEE_USER = dir
        ODISEE_TMP = dir.resolve('tmp')
        ODISEE_DEPLOY = dir.resolve('deploy')
        Files.createDirectories(ODISEE_TMP)
        Files.createDirectories(ODISEE_DEPLOY)
    }

    static void dumpEnv() {
        log.info 'Odisee environment variables:'
        log.info "  JAVA_HOME:     ${JAVA_HOME}"
        log.info "  Java Version:  ${System.getProperty('java.version')}"
        log.info "  ODISEE_HOME:   ${ODISEE_HOME}"
        log.info "  ODISEE_VAR:    ${ODISEE_VAR}"
        if (ORGME_SUBSYSTEM_DIR != null) {
            log.info "  OrgMe subsystem: data folder ${ORGME_SUBSYSTEM_DIR}, plain HTTP on 127.0.0.1:8080"
        }
        String tokenFile = System.getenv('ORGME_TOKEN_FILE') ?: System.getProperty('ORGME_TOKEN_FILE')
        if (tokenFile) {
            log.info "  OrgMe token file: ${tokenFile} (login as the user orgme)"
        }
        if (ODISEE_DEBUG) {
            log.info "  ODISEE_DEBUG  =${ODISEE_DEBUG}"
        }
        if (ODISEE_PROFILE) {
            log.info "  ODISEE_PROFILE=${ODISEE_PROFILE}"
        }
    }

}
