package com.taskly.dashboard;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.format.annotation.DateTimeFormat.ISO;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.taskly.common.UsuarioLogado;
import com.taskly.dashboard.DashboardDtos.Dashboard;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

	private final DashboardService dashboardService;

	public DashboardController(DashboardService dashboardService) {
		this.dashboardService = dashboardService;
	}

	@GetMapping
	public Dashboard dashboard(@AuthenticationPrincipal Jwt jwt,
			@RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate inicio,
			@RequestParam(required = false) @DateTimeFormat(iso = ISO.DATE) LocalDate fim,
			@RequestParam(required = false) Long projetoId) {
		return dashboardService.gerar(UsuarioLogado.de(jwt), inicio, fim, projetoId);
	}

}
