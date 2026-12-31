package com.bookmyshow.ai.tools;

import com.bookmyshow.ai.client.BookingClient;
import com.bookmyshow.ai.client.MovieClient;
import com.bookmyshow.ai.client.SeatClient;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Component
@RequiredArgsConstructor
public class BookingTools {

    private final MovieClient movieClient;
    private final SeatClient seatClient;
    private final BookingClient bookingClient;

    @Tool(description = "Search for movies by title (partial, case-insensitive). Returns id, title, genre, language and duration.")
    public String searchMovies(@ToolParam(description = "Movie title or part of it") String title) {
        log.info("AI Tool: searching movies with title '{}'", title);
        try {
            String q = title == null ? "" : title.trim().toLowerCase();
            List<Map<String, Object>> matches = movieClient.getAllMovies().stream()
                    .filter(m -> String.valueOf(m.get("title")).toLowerCase().contains(q))
                    .toList();
            if (matches.isEmpty()) {
                return "No movies found matching '" + title + "'";
            }
            return matches.stream().map(this::formatMovie).collect(Collectors.joining("\n"));
        } catch (Exception e) {
            return errorMessage("search movies", e);
        }
    }

    @Tool(description = "Get all movies currently available.")
    public String getAllMovies() {
        log.info("AI Tool: getting all movies");
        try {
            List<Map<String, Object>> movies = movieClient.getAllMovies();
            if (movies.isEmpty()) {
                return "No movies are available right now.";
            }
            return movies.stream().map(this::formatMovie).collect(Collectors.joining("\n"));
        } catch (Exception e) {
            return errorMessage("load movies", e);
        }
    }

    @Tool(description = "Get shows for a movie, optionally filtered by city. Returns show ID, theatre, city, start time and ticket price.")
    public String getShows(@ToolParam(description = "Movie ID") Long movieId,
                           @ToolParam(description = "City name to filter by (optional, can be null)", required = false) String city) {
        log.info("AI Tool: getting shows for movie {} in city {}", movieId, city);
        try {
            List<Map<String, Object>> shows = movieClient.getShows(movieId).stream()
                    .filter(s -> city == null || city.isBlank()
                            || city.equalsIgnoreCase(String.valueOf(s.get("city"))))
                    .toList();
            if (shows.isEmpty()) {
                return "No shows available" + (city != null && !city.isBlank() ? " in " + city : "") + ".";
            }
            return shows.stream()
                    .map(s -> String.format("Show ID: %s | %s, %s | %s | Rs. %s",
                            s.get("showId"), s.get("theatreName"), s.get("city"),
                            s.get("startTime"), s.get("price")))
                    .collect(Collectors.joining("\n"));
        } catch (Exception e) {
            return errorMessage("load shows", e);
        }
    }

    @Tool(description = "Get the available seats for a show (seat numbers that are free to book).")
    public String getAvailableSeats(@ToolParam(description = "Show ID") Long showId) {
        log.info("AI Tool: getting seats for show {}", showId);
        try {
            List<String> available = seatClient.getSeats(showId).stream()
                    .filter(s -> "AVAILABLE".equals(String.valueOf(s.get("status"))))
                    .map(s -> String.valueOf(s.get("seatNumber")))
                    .toList();
            if (available.isEmpty()) {
                return "No seats are available for this show.";
            }
            return available.size() + " seats available: " + String.join(", ", available);
        } catch (Exception e) {
            return errorMessage("load seats", e);
        }
    }

    @Tool(description = "Create a booking for specific seats of a show. Only call this after the user has confirmed the show and seats. "
            + "The booking is PENDING: seats are held for 5 minutes and the user must complete payment in the app.")
    public String createBooking(@ToolParam(description = "Show ID") Long showId,
                                @ToolParam(description = "Comma-separated seat numbers like A1,A2,A3") String seatNumbers,
                                ToolContext toolContext) {
        // The user id comes from the authenticated request, NOT from the AI model
        Long userId = Long.valueOf(String.valueOf(toolContext.getContext().get("userId")));
        log.info("AI Tool: creating booking for show {} seats {} user {}", showId, seatNumbers, userId);
        try {
            List<String> seats = Arrays.stream(seatNumbers.split(","))
                    .map(String::trim).filter(s -> !s.isEmpty()).toList();
            Map<String, Object> request = Map.of("showId", showId, "seatNumbers", seats);
            Map<String, Object> response = bookingClient.createBooking(request, userId);
            return String.format(
                    "Booking created! Booking ID: %s | Seats: %s | Amount: Rs. %s | Status: %s. "
                            + "The seats are held for 5 minutes - open My Bookings in the app to complete the payment.",
                    response.get("bookingId"), response.get("seats"),
                    response.get("amount"), response.get("status"));
        } catch (FeignException.Conflict e) {
            return "Sorry, one or more of those seats were just taken. Please check the available seats again and pick different ones.";
        } catch (Exception e) {
            return errorMessage("create the booking", e);
        }
    }

    private String formatMovie(Map<String, Object> m) {
        return String.format("ID: %s | %s (%s, %s) - %s mins",
                m.get("id"), m.get("title"), m.get("genre"), m.get("language"), m.get("durationMinutes"));
    }

    private String errorMessage(String action, Exception e) {
        log.warn("AI Tool failed to {}: {}", action, e.getMessage());
        return "Sorry, I could not " + action + " right now. Please try again in a moment.";
    }
}
