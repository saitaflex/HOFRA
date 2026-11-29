package com.hofra.app.nearby;

import java.util.List;

/**
 * Abstraction over {@link NearbyTicketsService} so {@link NearbyTicketsPresenter}
 * can be unit tested with a fake implementation without Firebase or Android.
 */
public interface NearbyTicketsGateway {

    interface Callback {
        void onSuccess(List<NearbyTicket> tickets);

        void onError(Exception error);
    }

    void loadNearbyTickets(double lat, double lng, Callback callback);
}
