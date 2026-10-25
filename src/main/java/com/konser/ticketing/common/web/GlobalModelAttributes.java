package com.konser.ticketing.common.web;

import com.konser.ticketing.auth.service.AppUserDetails;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** Menyediakan "currentUser" untuk semua template (null bila belum login). */
@ControllerAdvice
public class GlobalModelAttributes {

    @ModelAttribute("currentUser")
    public AppUserDetails currentUser(@AuthenticationPrincipal AppUserDetails user) {
        return user;
    }
}
