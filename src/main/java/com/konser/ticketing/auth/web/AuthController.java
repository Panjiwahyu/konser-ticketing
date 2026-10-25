package com.konser.ticketing.auth.web;

import com.konser.ticketing.auth.dto.RegisterForm;
import com.konser.ticketing.auth.service.AuthService;
import com.konser.ticketing.auth.service.EmailSudahTerdaftarException;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;

@Controller
public class AuthController {

    private final AuthService auth;

    public AuthController(AuthService auth) {
        this.auth = auth;
    }

    @GetMapping("/login")
    public String login() {
        return "login";
    }

    @GetMapping("/register")
    public String registerForm(Model model) {
        model.addAttribute("form", new RegisterForm());
        return "register";
    }

    @PostMapping("/register")
    public String register(@Valid @ModelAttribute("form") RegisterForm form, BindingResult errors) {
        if (!errors.hasFieldErrors("password") && !errors.hasFieldErrors("konfirmasi")
                && !String.valueOf(form.getPassword()).equals(form.getKonfirmasi())) {
            errors.rejectValue("konfirmasi", "mismatch", "Konfirmasi kata sandi tidak sama.");
        }
        if (errors.hasErrors()) {
            return "register";
        }
        try {
            auth.registrasi(form);
        } catch (EmailSudahTerdaftarException e) {
            errors.rejectValue("email", "duplicate", "Email sudah digunakan.");
            return "register";
        }
        return "redirect:/login?registered";
    }
}
