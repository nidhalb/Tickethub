package com.tickethub.service;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.tickethub.dto.MeDto;
import com.tickethub.dto.TeamSummaryDto;
import com.tickethub.entity.User;

@Service
public class MeService {

    private final CurrentUserService currentUserService;

    public MeService(CurrentUserService currentUserService) {
        this.currentUserService = currentUserService;
    }

    @Transactional(readOnly = true)
    public MeDto getMe() {
        User user = currentUserService.getCurrentUser();
        List<String> roles = currentUserService.roles();

        TeamSummaryDto team = user.getTeam() == null
                ? null
                : new TeamSummaryDto(user.getTeam().getId(), user.getTeam().getName());

        return new MeDto(
                user.getId(),
                currentUserService.username(),
                user.getName(),
                user.getEmail(),
                roles,
                currentUserService.permissions(),
                user.getBusinessRole(),
                team,
                menusFor(roles));
    }

    private List<String> menusFor(List<String> roles) {
        List<String> menus = new ArrayList<>();
        menus.add("DASHBOARD");
        if (roles.contains(CurrentUserService.SUPER_USER)) {
            menus.add("TEAMS");
        }
        if (roles.contains(CurrentUserService.TEAM_ADMIN)) {
            menus.add("MY_TEAM");
        }
        menus.add("TICKETS");
        menus.add("PROFILE");
        return menus;
    }
}
