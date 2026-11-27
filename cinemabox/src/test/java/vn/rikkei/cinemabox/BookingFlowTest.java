package vn.rikkei.cinemabox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import vn.rikkei.cinemabox.booking.BookingRepository;
import vn.rikkei.cinemabox.movie.MovieRepository;
import vn.rikkei.cinemabox.showtime.RoomRepository;
import vn.rikkei.cinemabox.showtime.Showtime;
import vn.rikkei.cinemabox.showtime.ShowtimeRepository;

@SpringBootTest
@AutoConfigureMockMvc
class BookingFlowTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ShowtimeRepository showtimeRepository;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private MovieRepository movieRepository;

    @Autowired
    private RoomRepository roomRepository;

    private Showtime createTestShowtime(long price, int availableSeats) {
        Showtime st = new Showtime();
        st.setMovie(movieRepository.findById(1L).orElseThrow());
        st.setRoom(roomRepository.findById(1L).orElseThrow());
        st.setStartTime(LocalDateTime.of(2026, 12, 20, 19, 0));
        st.setPrice(price);
        st.setAvailableSeats(availableSeats);
        return showtimeRepository.save(st);
    }

    @Test
    void datVeThanhCongGiamGiaGoldVaTruGhe() throws Exception {
        Showtime st = createTestShowtime(100_000L, 10);
        String body = """
                {
                  "customerId": 1,
                  "showtimeId": %d,
                  "quantity": 2
                }
                """.formatted(st.getId());

        mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.totalAmount").value(180000))
                .andExpect(jsonPath("$.paymentRef", startsWith("PAY-")));

        Showtime updated = showtimeRepository.findById(st.getId()).orElseThrow();
        assertThat(updated.getAvailableSeats()).isEqualTo(8);
    }

    @Test
    void thanhToanLoiHoanTacSoGhe() throws Exception {
        Showtime st = createTestShowtime(600_000L, 5);
        long bookingsBefore = bookingRepository.count();

        String body = """
                {
                  "customerId": 2,
                  "showtimeId": %d,
                  "quantity": 2
                }
                """.formatted(st.getId());

        mvc.perform(post("/api/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isPaymentRequired())
                .andExpect(jsonPath("$.error").value("PAYMENT_FAILED"));

        Showtime afterFail = showtimeRepository.findById(st.getId()).orElseThrow();
        assertThat(afterFail.getAvailableSeats()).isEqualTo(5);
        assertThat(bookingRepository.count()).isEqualTo(bookingsBefore);
    }

    @Test
    void datVeDongThoiKhongBanVuotSoGhe() throws Exception {
        Showtime st = createTestShowtime(100_000L, 5);
        int threads = 10;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);

        String body = """
                {
                  "customerId": 2,
                  "showtimeId": %d,
                  "quantity": 1
                }
                """.formatted(st.getId());

        List<Callable<Integer>> tasks = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            tasks.add(() -> {
                ready.countDown();
                start.await();
                MvcResult res = mvc.perform(post("/api/bookings")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body))
                        .andReturn();
                return res.getResponse().getStatus();
            });
        }

        List<Future<Integer>> futures = new ArrayList<>();
        for (Callable<Integer> task : tasks) {
            futures.add(pool.submit(task));
        }

        ready.await();
        start.countDown();

        int successCount = 0;
        int conflictCount = 0;
        for (Future<Integer> future : futures) {
            int code = future.get();
            if (code == 201) {
                successCount++;
            } else if (code == 409) {
                conflictCount++;
            }
        }
        pool.shutdown();

        assertThat(successCount).isEqualTo(5);
        assertThat(conflictCount).isEqualTo(5);

        Showtime after = showtimeRepository.findById(st.getId()).orElseThrow();
        assertThat(after.getAvailableSeats()).isEqualTo(0);
    }
}
