package server.control;

import common.Tour;
import common.TourStop;
import server.TourRepository;

import java.util.List;

/**
 * City tours: list by city, create/update with ordered {@link common.TourStop} lists, optional cover image bytes.
 */
public class TourController {

    private final TourRepository repo = new TourRepository();

    public List<Tour> getToursByCity(int cityId) {
        return repo.getToursByCity(cityId);
    }

    public int addTour(int cityId, String description, List<TourStop> stops) {
        return repo.addTour(cityId, description, stops);
    }

    public void updateTour(int tourId, String description, List<TourStop> stops) {
        repo.updateTour(tourId, description, stops);
    }

    public void deleteTour(int tourId) {
        repo.deleteTour(tourId);
    }
}
