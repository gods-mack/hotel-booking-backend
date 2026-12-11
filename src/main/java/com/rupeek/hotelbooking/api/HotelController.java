package com.rupeek.hotelbooking.api;

import com.rupeek.hotelbooking.domain.HotelException;
import com.rupeek.hotelbooking.domain.HotelModels.*;
import com.rupeek.hotelbooking.service.HotelService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpHeaders;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

@RestController
@RequestMapping("/api")
public class HotelController {
    private final HotelService service;
    public HotelController(HotelService service) { this.service=service; }
    public record OwnerRequest(@NotBlank String name) {}
    public record LocationRequest(@NotBlank String city, String locality) {}
    public record RoomRequest(@NotBlank String id, @NotBlank String name, @Min(1) int capacity, @Min(1) int inventory, @DecimalMin("0.0") BigDecimal nightlyRate) {}
    public record PropertyRequest(@NotBlank String ownerId, @NotBlank String name, @Valid LocationRequest location, @Min(1) @Max(5) int stars, Set<String> amenities, @NotEmpty List<@Valid RoomRequest> roomTypes) {}
    public record BookingRequest(@NotBlank String propertyId,@NotBlank String roomTypeId,@NotNull LocalDate checkIn,@NotNull LocalDate checkOut,@Min(1) int guests) {}
    public record PaymentRequest(@NotBlank String method) {}
    @PostMapping("/owners") public OwnerGroup owner(@Valid @RequestBody OwnerRequest r) { return service.createOwner(r.name()); }
    @PostMapping("/properties") public Property property(@Valid @RequestBody PropertyRequest r) {
        List<RoomType> rooms=r.roomTypes().stream().map(x->new RoomType(x.id(),x.name(),x.capacity(),x.inventory(),x.nightlyRate())).toList();
        return service.addProperty(r.ownerId(),r.name(),new Location(r.location().city(),r.location().locality()),r.stars(),r.amenities(),rooms);
    }
    @GetMapping("/properties") public List<Property> search(@RequestParam(required=false) String city,@RequestParam(required=false) String locality,
            @RequestParam(required=false) LocalDate checkIn,@RequestParam(required=false) LocalDate checkOut,@RequestParam(required=false) Integer guests,
            @RequestParam(required=false) BigDecimal minPrice,@RequestParam(required=false) BigDecimal maxPrice,@RequestParam(required=false) Integer minStars,
            @RequestParam(required=false) Set<String> amenities) { return service.search(city,locality,checkIn,checkOut,guests,minPrice,maxPrice,minStars,amenities); }
    @PostMapping("/bookings") public Booking book(@Valid @RequestBody BookingRequest r) { return service.book(r.propertyId(),r.roomTypeId(),r.checkIn(),r.checkOut(),r.guests()); }
    @GetMapping("/bookings") public List<Booking> bookings() { return service.bookings(); }
    @GetMapping("/bookings/{id}") public Booking booking(@PathVariable String id) { return service.booking(id); }
    @PostMapping("/bookings/{id}/payments") public Payment pay(@PathVariable String id,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody PaymentRequest r) { return service.pay(id,r.method(),idempotencyKey); }
    @PostMapping("/bookings/{id}/cancellation") public Map<String,Object> cancel(@PathVariable String id) { return service.cancel(id); }
    @ExceptionHandler(HotelException.class) public ResponseEntity<Map<String,String>> hotelError(HotelException e) { return ResponseEntity.status(e.status()).body(Map.of("error",e.getMessage())); }
    @ExceptionHandler(MethodArgumentNotValidException.class) public ResponseEntity<Map<String,String>> validation(MethodArgumentNotValidException e) { return ResponseEntity.badRequest().body(Map.of("error","Request validation failed")); }
}
