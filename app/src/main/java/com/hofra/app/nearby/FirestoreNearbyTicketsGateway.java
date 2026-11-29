package com.hofra.app.nearby;

/**
 * {@link NearbyTicketsGateway} backed by {@link NearbyTicketsService}.
 */
public final class FirestoreNearbyTicketsGateway implements NearbyTicketsGateway {

    private NearbyTicketsService service;

    public FirestoreNearbyTicketsGateway() {
    }

    FirestoreNearbyTicketsGateway(NearbyTicketsService service) {
        this.service = service;
    }

    @Override
    public void loadNearbyTickets(double lat, double lng, Callback callback) {
        try {
            if (service == null) {
                service = new NearbyTicketsService();
            }
            service.getNearbyTickets(lat, lng)
                    .addOnSuccessListener(callback::onSuccess)
                    .addOnFailureListener(callback::onError);
        } catch (RuntimeException e) {
            callback.onError(e);
        }
    }
}
