package com.exemple.rest;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

/** Ressource /calcul : calculs directs, rien n'est enregistré côté serveur. */
@Path("/calcul")
public class CalculRest {

    private final Calculatrice calculService = new Calculatrice();

    private static final String ERREUR_DIVISION = "Erreur : division par 0 impossible";

    @GET
    @Path("/somme")
    @Produces(MediaType.TEXT_PLAIN)
    public Response somme(@QueryParam("a") int a, @QueryParam("b") int b) {
        return Response.ok(calculService.somme(a, b)).build();
    }

    // D.1 (fait seul)
    @GET
    @Path("/soustraction")
    @Produces(MediaType.TEXT_PLAIN)
    public Response soustraction(@QueryParam("a") int a, @QueryParam("b") int b) {
        return Response.ok(calculService.soustraction(a, b)).build();
    }

    // D.1 (fait seul)
    @GET
    @Path("/produit")
    @Produces(MediaType.TEXT_PLAIN)
    public Response produit(@QueryParam("a") int a, @QueryParam("b") int b) {
        return Response.ok(calculService.produit(a, b)).build();
    }

    // D.2 : division avec gestion de l'erreur client (400)
    @GET
    @Path("/division")
    @Produces(MediaType.TEXT_PLAIN)
    public Response division(@QueryParam("a") int a, @QueryParam("b") int b) {
        if (b == 0) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(ERREUR_DIVISION)
                    .build();
        }
        return Response.ok(calculService.division(a, b)).build();
    }

    // D.4 : paramètres dans le chemin
    @GET
    @Path("/produit/{a}/{b}")
    @Produces(MediaType.TEXT_PLAIN)
    public Response produitChemin(@PathParam("a") int a, @PathParam("b") int b) {
        return Response.ok(calculService.produit(a, b)).build();
    }

    // E.2 : réponse JSON
    @GET
    @Path("/somme/detail")
    @Produces(MediaType.APPLICATION_JSON)
    public Response sommeDetail(@QueryParam("a") int a, @QueryParam("b") int b) {
        Resultat resultat = new Resultat("somme", a, b, calculService.somme(a, b));
        return Response.ok(resultat).build();
    }

    // E.4 (exercice) : division en JSON, 400 si b = 0
    @GET
    @Path("/division/detail")
    @Produces(MediaType.APPLICATION_JSON)
    public Response divisionDetail(@QueryParam("a") int a, @QueryParam("b") int b) {
        if (b == 0) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity("{\"erreur\":\"" + ERREUR_DIVISION + "\"}")
                    .build();
        }
        Resultat resultat = new Resultat("division", a, b, calculService.division(a, b));
        return Response.ok(resultat).build();
    }
}
