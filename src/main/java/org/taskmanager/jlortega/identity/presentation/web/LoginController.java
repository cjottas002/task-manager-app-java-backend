package org.taskmanager.jlortega.identity.presentation.web;

import org.springframework.core.env.Environment;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.Arrays;

@Controller
public final class LoginController {

	private final Environment environment;

	public LoginController(Environment environment) {
		this.environment = environment;
	}

	@GetMapping("/login")
	public String login(Model model) {
		var demoProfile = Arrays.asList(environment.getActiveProfiles()).contains("demo");
		model.addAttribute("showDemoCredentials", demoProfile);
		return "auth/login";
	}
}
