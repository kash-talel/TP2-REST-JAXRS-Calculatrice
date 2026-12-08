package com.exemple.rest;

import jakarta.ws.rs.ApplicationPath;
import jakarta.ws.rs.core.Application;

/** Active JAX-RS : toutes les URI du service commencent par /api. */
@ApplicationPath("/api")
public class RestApplication extends Application {
    // L'annotation suffit pour activer JAX-RS
}
