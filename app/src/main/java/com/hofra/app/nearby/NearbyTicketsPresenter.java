package com.hofra.app.nearby;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Plain Java presenter coordinating nearby-ticket loading, formatting, and state transitions.
 */
public class NearbyTicketsPresenter {

    public interface View {
        void render(NearbyTicketsUiState state);
    }

    private static final Comparator<NearbyTicket> NEAREST_FIRST = (a, b) -> {
        int cmp = Double.compare(a.distanceMeters, b.distanceMeters);
        if (cmp != 0) {
            return cmp;
        }
        String idA = a.id == null ? "" : a.id;
        String idB = b.id == null ? "" : b.id;
        return idA.compareTo(idB);
    };

    private final NearbyTicketsGateway gateway;
    private final View view;
    private int activeRequestId;

    public NearbyTicketsPresenter(NearbyTicketsGateway gateway, View view) {
        if (gateway == null || view == null) {
            throw new IllegalArgumentException("Gateway and View must not be null");
        }
        this.gateway = gateway;
        this.view = view;
    }

    public void onLoading() {
        activeRequestId++;
        view.render(NearbyTicketsUiState.loading());
    }

    public void onPermissionDenied() {
        activeRequestId++;
        view.render(NearbyTicketsUiState.error(
                NearbyTicketsUiState.ErrorType.PERMISSION_DENIED, null));
    }

    public void onLocationUnavailable() {
        activeRequestId++;
        view.render(NearbyTicketsUiState.error(
                NearbyTicketsUiState.ErrorType.LOCATION_UNAVAILABLE, null));
    }

    public void loadForLocation(double lat, double lng) {
        final int requestId = ++activeRequestId;
        view.render(NearbyTicketsUiState.loading());

        try {
            gateway.loadNearbyTickets(lat, lng, new NearbyTicketsGateway.Callback() {
                @Override
                public void onSuccess(List<NearbyTicket> tickets) {
                    if (requestId != activeRequestId) {
                        return;
                    }
                    if (tickets == null || tickets.isEmpty()) {
                        view.render(NearbyTicketsUiState.empty());
                        return;
                    }
                    List<NearbyTicket> sorted = new ArrayList<>(tickets);
                    sorted.sort(NEAREST_FIRST);

                    List<NearbyTicketsUiState.Item> items = new ArrayList<>(sorted.size());
                    for (NearbyTicket ticket : sorted) {
                        if (ticket == null) {
                            continue;
                        }
                        String id = ticket.id == null ? "" : ticket.id;
                        String status = (ticket.status == null || ticket.status.trim().isEmpty())
                                ? "UNKNOWN"
                                : ticket.status;
                        items.add(new NearbyTicketsUiState.Item(
                                id,
                                status,
                                DistanceFormatter.format(ticket.distanceMeters),
                                ticket.distanceMeters,
                                ticket.latitude,
                                ticket.longitude));
                    }
                    if (items.isEmpty()) {
                        view.render(NearbyTicketsUiState.empty());
                    } else {
                        view.render(NearbyTicketsUiState.content(items));
                    }
                }

                @Override
                public void onError(Exception error) {
                    if (requestId != activeRequestId) {
                        return;
                    }
                    String detail = error == null ? null : error.getMessage();
                    view.render(NearbyTicketsUiState.error(
                            NearbyTicketsUiState.ErrorType.SERVICE_ERROR, detail));
                }
            });
        } catch (RuntimeException e) {
            if (requestId == activeRequestId) {
                view.render(NearbyTicketsUiState.error(
                        NearbyTicketsUiState.ErrorType.SERVICE_ERROR, e.getMessage()));
            }
        }
    }
}
