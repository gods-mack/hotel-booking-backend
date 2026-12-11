package com.rupeek.hotelbooking;

import com.rupeek.hotelbooking.domain.HotelException;
import com.rupeek.hotelbooking.domain.HotelModels.*;
import com.rupeek.hotelbooking.repository.*;
import com.rupeek.hotelbooking.service.*;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import java.time.LocalDate;

class HotelServiceTest {
    private final HotelService service = new HotelService(new TestHotelRepository(), new TestBookingRepository(), new MockPaymentProcessor(), new FullRefundPolicy(), new NightlyRatePricingStrategy());
    private final LocalDate in=LocalDate.now().plusDays(10), out=LocalDate.now().plusDays(12);
    private Property property(int inventory) {
        OwnerGroup owner=service.createOwner("Owner");
        return service.addProperty(owner.id(),"Hotel",new Location("Pune","Koregaon Park"),4,Set.of("wifi"),List.of(new RoomType("deluxe","Deluxe",2,inventory,new BigDecimal("100"))));
    }

    private static class TestBookingRepository implements BookingRepository {
        private final Map<String, Booking> stored = new ConcurrentHashMap<>();
        public void save(Booking booking) { stored.put(booking.id(), booking); }
        public Optional<Booking> find(String id) { return Optional.ofNullable(stored.get(id)); }
        public List<Booking> all() { return List.copyOf(stored.values()); }
        public boolean hasCapacity(String propertyId, String roomTypeId, LocalDate start, LocalDate end, int inventory) {
            long occupied = all().stream()
                    .filter(b -> b.propertyId().equals(propertyId) && b.roomTypeId().equals(roomTypeId))
                    .filter(b -> b.status() != BookingStatus.CANCELLED)
                    .filter(b -> b.checkIn().isBefore(end) && start.isBefore(b.checkOut()))
                    .count();
            return occupied < inventory;
        }
    }

    private static class TestHotelRepository implements HotelRepository {
        private final Map<String, Property> properties = new ConcurrentHashMap<>();
        private final Map<String, OwnerGroup> owners = new ConcurrentHashMap<>();
        public void saveProperty(Property property) { properties.put(property.id(), property); }
        public Optional<Property> property(String id) { return Optional.ofNullable(properties.get(id)); }
        public List<Property> properties() { return List.copyOf(properties.values()); }
        public void saveOwner(OwnerGroup owner) { owners.put(owner.id(), owner); }
        public Optional<OwnerGroup> owner(String id) { return Optional.ofNullable(owners.get(id)); }
    }
    @Test void bookingPaymentCancellationReleasesInventory() {
        Property p=property(1); Booking b=service.book(p.id(),"deluxe",in,out,2);
        assertEquals(BookingStatus.PENDING_PAYMENT,b.status());
        assertTrue(service.pay(b.id(),"CARD","pay-1").successful());
        assertEquals(BookingStatus.CONFIRMED,service.booking(b.id()).status());
        assertEquals(new BigDecimal("200"),service.cancel(b.id()).get("refundAmount"));
        assertEquals(1,service.search("Pune",null,in,out,2,null,null,null,null).size());
        assertEquals(BookingStatus.CANCELLED,service.booking(b.id()).status());
    }
    @Test void overlappingBookingIsRejectedAndFailedPaymentDoesNotReserveForever() {
        Property p=property(1); Booking b=service.book(p.id(),"deluxe",in,out,1);
        assertThrows(HotelException.class,()->service.book(p.id(),"deluxe",in,out,1));
        service.pay(b.id(),"FAIL","pay-fail");
        assertEquals(1,service.search("Pune",null,in,out,1,null,null,null,null).size());
    }
    @Test void adjacentDatesDoNotOverlap() {
        Property p=property(1); service.book(p.id(),"deluxe",in,out,1);
        assertDoesNotThrow(()->service.book(p.id(),"deluxe",out,out.plusDays(1),1));
    }

    @Test void simultaneousBookingsCannotOversellLastRoom() throws Exception {
        Property p = property(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        Callable<Boolean> attempt = () -> {
            ready.countDown();
            start.await();
            try {
                service.book(p.id(), "deluxe", in, out, 1);
                return true;
            } catch (HotelException expected) {
                return false;
            }
        };
        Future<Boolean> first = pool.submit(attempt);
        Future<Boolean> second = pool.submit(attempt);
        assertTrue(ready.await(2, TimeUnit.SECONDS));
        start.countDown();
        int accepted = (first.get(2, TimeUnit.SECONDS) ? 1 : 0)
                + (second.get(2, TimeUnit.SECONDS) ? 1 : 0);
        pool.shutdownNow();

        assertEquals(1, accepted);
    }

    @Test void paymentReplayReturnsOriginalResultWithoutChangingBooking() {
        Property p = property(1);
        Booking booking = service.book(p.id(), "deluxe", in, out, 1);
        Payment original = service.pay(booking.id(), "FAIL", "request-1");
        Payment replay = service.pay(booking.id(), "CARD", "request-1");

        assertEquals(original, replay);
        assertEquals(BookingStatus.PAYMENT_FAILED, service.booking(booking.id()).status());
    }

    @Test void pricingCanBeReplacedWithoutChangingBookingFlow() {
        HotelService discounted = new HotelService(
                new TestHotelRepository(), new TestBookingRepository(), new MockPaymentProcessor(),
                new FullRefundPolicy(), (property, room, checkIn, checkOut) -> new BigDecimal("75.00"));
        OwnerGroup owner = discounted.createOwner("Owner");
        Property p = discounted.addProperty(owner.id(), "Hotel", new Location("Pune", "Central"), 4,
                Set.of(), List.of(new RoomType("standard", "Standard", 2, 1, new BigDecimal("100"))));

        Booking booking = discounted.book(p.id(), "standard", in, out, 1);
        assertEquals(new BigDecimal("75.00"), booking.amount());
    }
}
