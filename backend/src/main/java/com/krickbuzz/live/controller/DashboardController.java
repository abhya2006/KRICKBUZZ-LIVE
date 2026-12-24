package com.krickbuzz.live.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** Serve the React entry point for browser navigation to dashboard pages. */
@Controller
public class DashboardController {
    @GetMapping({"/match-centre", "/matches/{id}", "/login", "/signup", "/admin"})
    public String dashboard() {
        return "forward:/index.html";
    }
}
