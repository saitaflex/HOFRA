package com.hofra.app.nearby;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;

public class NearbyTicketsPresenterTest {

    private static final class RecordingView implements NearbyTicketsPresenter.View {
        final List<NearbyTicketsUiState> states = new ArrayList<>();

        @Override
        public void render(NearbyTicketsUiState state) {
            states.add(state);
        }

        NearbyTicketsUiState latest() {
            return states.get(states.size() - 1);
        }
    }

    @Test
    public void loadSuccessEmitsLoadingThenSortedFormattedContent() {
        NearbyTicketsGateway fakeGateway = (lat, lng, cb) -> cb.onSuccess(Arrays.asList(
                new NearbyTicket("t-far", 36.827, 10.181, "APPROVED", 2340.0),
                new NearbyTicket("t-near", 36.814, 10.181, "PENDING", 850.0),
                new NearbyTicket("t-mid", 36.819, 10.181, "IN_REPAIR", 1500.0)
        ));
        RecordingView view = new RecordingView();
        NearbyTicketsPresenter presenter = new NearbyTicketsPresenter(fakeGateway, view);

        presenter.loadForLocation(36.8065, 10.1815);

        assertEquals(2, view.states.size());
        assertEquals(NearbyTicketsUiState.Status.LOADING, view.states.get(0).status);

        NearbyTicketsUiState content = view.latest();
        assertEquals(NearbyTicketsUiState.Status.CONTENT, content.status);
        assertEquals(3, content.items.size());
        assertEquals("t-near", content.items.get(0).id);
        assertEquals("850 m", content.items.get(0).formattedDistance);
        assertEquals("PENDING", content.items.get(0).status);

        assertEquals("t-mid", content.items.get(1).id);
        assertEquals("1.5 km", content.items.get(1).formattedDistance);

        assertEquals("t-far", content.items.get(2).id);
        assertEquals("2.3 km", content.items.get(2).formattedDistance);
    }

    @Test
    public void loadEmptyEmitsLoadingThenEmptyState() {
        NearbyTicketsGateway fakeGateway = (lat, lng, cb) -> cb.onSuccess(Collections.emptyList());
        RecordingView view = new RecordingView();
        NearbyTicketsPresenter presenter = new NearbyTicketsPresenter(fakeGateway, view);

        presenter.loadForLocation(36.8065, 10.1815);

        assertEquals(2, view.states.size());
        assertEquals(NearbyTicketsUiState.Status.LOADING, view.states.get(0).status);
        assertEquals(NearbyTicketsUiState.Status.EMPTY, view.latest().status);
    }

    @Test
    public void loadErrorEmitsLoadingThenServiceErrorState() {
        NearbyTicketsGateway fakeGateway = (lat, lng, cb) -> cb.onError(new RuntimeException("Network down"));
        RecordingView view = new RecordingView();
        NearbyTicketsPresenter presenter = new NearbyTicketsPresenter(fakeGateway, view);

        presenter.loadForLocation(36.8065, 10.1815);

        assertEquals(2, view.states.size());
        assertEquals(NearbyTicketsUiState.Status.LOADING, view.states.get(0).status);
        assertEquals(NearbyTicketsUiState.Status.ERROR, view.latest().status);
        assertEquals(NearbyTicketsUiState.ErrorType.SERVICE_ERROR, view.latest().errorType);
        assertEquals("Network down", view.latest().errorDetail);
    }

    @Test
    public void permissionDeniedAndLocationUnavailableEmitDistinctErrors() {
        NearbyTicketsGateway noopGateway = (lat, lng, cb) -> { };
        RecordingView view = new RecordingView();
        NearbyTicketsPresenter presenter = new NearbyTicketsPresenter(noopGateway, view);

        presenter.onPermissionDenied();
        assertEquals(NearbyTicketsUiState.Status.ERROR, view.latest().status);
        assertEquals(NearbyTicketsUiState.ErrorType.PERMISSION_DENIED, view.latest().errorType);

        presenter.onLocationUnavailable();
        assertEquals(NearbyTicketsUiState.Status.ERROR, view.latest().status);
        assertEquals(NearbyTicketsUiState.ErrorType.LOCATION_UNAVAILABLE, view.latest().errorType);
    }

    @Test
    public void loadSuccessPopulatesTicketCoordinates() {
        NearbyTicketsGateway fakeGateway = (lat, lng, cb) -> cb.onSuccess(Collections.singletonList(
                new NearbyTicket("t-pin", 36.8142, 10.1899, "APPROVED", 850.0)
        ));
        RecordingView view = new RecordingView();
        NearbyTicketsPresenter presenter = new NearbyTicketsPresenter(fakeGateway, view);

        presenter.loadForLocation(36.8065, 10.1815);

        NearbyTicketsUiState.Item item = view.latest().items.get(0);
        assertEquals(36.8142, item.latitude, 1e-6);
        assertEquals(10.1899, item.longitude, 1e-6);
    }
}
