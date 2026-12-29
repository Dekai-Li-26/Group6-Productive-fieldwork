package com.lidekai.smartpool.controller;

import com.lidekai.smartpool.common.LoginUser;
import com.lidekai.smartpool.dto.BookingRequest;
import com.lidekai.smartpool.dto.BookingView;
import com.lidekai.smartpool.exception.BusinessException;
import com.lidekai.smartpool.security.AdminOnly;
import com.lidekai.smartpool.service.AuthService;
import com.lidekai.smartpool.service.BookingService;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/bookings")
public class BookingController {

    private final BookingService bookingService;
    private final AuthService authService;

    public BookingController(BookingService bookingService, AuthService authService) {
        this.bookingService = bookingService;
        this.authService = authService;
    }

    @GetMapping("/my")
    public List<BookingView> myBookings(HttpSession session) {
        LoginUser user = authService.current(session);
        return bookingService.myBookings(user.id());
    }

    @AdminOnly
    @GetMapping
    public List<BookingView> allBookings() {
        return bookingService.allBookings();
    }

    @PostMapping
    public BookingView create(@RequestBody BookingRequest request, HttpSession session) {
        LoginUser user = authService.current(session);
        return bookingService.create(user.id(), request);
    }

    @PutMapping("/{id}/cancel")
    public BookingView cancel(@PathVariable("id") long id, HttpSession session) {
        LoginUser user = authService.current(session);
        return bookingService.cancel(user.id(), id);
    }
}
