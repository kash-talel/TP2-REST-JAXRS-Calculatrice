package com.exemple.rest;

import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/** Ressource /operations : historique des calculs (CRUD en mémoire). */
@Path("/operations")
@Produces(MediaType.APPLICATION_JSON)
public class OperationRest {

    // "static" : JAX-RS crée une instance de OperationRest par requête,
    // l'historique doit donc appartenir à la classe pour être partagé.
    private static final Map<Integer, Operation> OPERATIONS = new ConcurrentHashMap<>();
    private static final AtomicInteger COMPTEUR = new AtomicInteger(0);

    private static final String ERREUR_CALCUL = "{\"erreur\":\"Calcul impossible\"}";

    private final Calculatrice calculService = new Calculatrice();

    /** Calcule le résultat et le range dans l'opération. Retourne false si le calcul est impossible. */
    private boolean calculer(Operation op) {
        if (op == null || op.getOperateur() == null) {
            return false;
        }
        switch (op.getOperateur()) {
            case "somme":
                op.setResultat(calculService.somme(op.getA(), op.getB()));
                return true;
            case "soustraction":
                op.setResultat(calculService.soustraction(op.getA(), op.getB()));
                return true;
            case "produit":
                op.setResultat(calculService.produit(op.getA(), op.getB()));
                return true;
            case "division":
                if (op.getB() == 0) {
                    return false;
                }
                op.setResultat(calculService.division(op.getA(), op.getB()));
                return true;
            default:
                return false;
        }
    }

    // POST /operations : crée une opération -> 201 + Location
    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    public Response creer(Operation op, @Context UriInfo uriInfo) {
        if (!calculer(op)) {
            return Response.status(Response.Status.BAD_REQUEST).entity(ERREUR_CALCUL).build();
        }
        int id = COMPTEUR.incrementAndGet();
        op.setId(id);
        OPERATIONS.put(id, op);
        URI location = uriInfo.getAbsolutePathBuilder().path(String.valueOf(id)).build();
        return Response.created(location).entity(op).build();
    }

    // GET /operations : toutes les opérations
    @GET
    public List<Operation> lister() {
        return new ArrayList<>(OPERATIONS.values());
    }

    // GET /operations/{id} : une opération, 404 si absente
    @GET
    @Path("/{id}")
    public Response lire(@PathParam("id") int id) {
        Operation op = OPERATIONS.get(id);
        if (op == null) {
            return Response.status(Response.Status.NOT_FOUND).build();
        }
        return Response.ok(op).build();
    }

    // F.4 (fait seul) : PUT /operations/{id} remplace l'opération
    @PUT
    @Path("/{id}")
    @Consumes(MediaType.APPLICATION_JSON)
    public Response modifier(@PathParam("id") int id, Operation op) {
        if (!OPERATIONS.containsKey(id)) {
            return Response.status(Response.Status.NOT_FOUND).build();
        }
        if (!calculer(op)) {
            return Response.status(Response.Status.BAD_REQUEST).entity(ERREUR_CALCUL).build();
        }
        op.setId(id);
        OPERATIONS.put(id, op);
        return Response.ok(op).build();
    }

    // F.5 (fait seul) : DELETE /operations/{id} -> 204, ou 404 si absente
    @DELETE
    @Path("/{id}")
    public Response supprimer(@PathParam("id") int id) {
        if (OPERATIONS.remove(id) == null) {
            return Response.status(Response.Status.NOT_FOUND).build();
        }
        return Response.noContent().build();
    }
}
