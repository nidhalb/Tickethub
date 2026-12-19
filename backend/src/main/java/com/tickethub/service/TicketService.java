package com.tickethub.service;

import java.time.Instant;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.tickethub.dto.CreateTicketRequest;
import com.tickethub.dto.TeamSummaryDto;
import com.tickethub.dto.TicketDto;
import com.tickethub.dto.UpdateTicketRequest;
import com.tickethub.dto.UserSummaryDto;
import com.tickethub.entity.AppRole;
import com.tickethub.entity.Team;
import com.tickethub.entity.Ticket;
import com.tickethub.entity.TicketPriority;
import com.tickethub.entity.TicketStatus;
import com.tickethub.entity.User;
import com.tickethub.repository.TeamRepository;
import com.tickethub.repository.TicketRepository;
import com.tickethub.repository.UserRepository;

@Service
@Transactional(readOnly = true)
public class TicketService {

    private final TicketRepository ticketRepository;
    private final TeamRepository teamRepository;
    private final UserRepository userRepository;
    private final CurrentUserService currentUserService;

    public TicketService(TicketRepository ticketRepository, TeamRepository teamRepository,
            UserRepository userRepository, CurrentUserService currentUserService) {
        this.ticketRepository = ticketRepository;
        this.teamRepository = teamRepository;
        this.userRepository = userRepository;
        this.currentUserService = currentUserService;
    }

    public Page<TicketDto> getTickets(String search, TicketStatus status, TicketPriority priority,
            Long teamId, Long assigneeId, Pageable pageable) {
        Specification<Ticket> spec = (root, query, cb) -> cb.isNull(root.get("deletedAt"));

        if (!currentUserService.hasRole(CurrentUserService.SUPER_USER)) {
            Long myTeamId = currentUserService.getCurrentUser().getTeam().getId();
            spec = spec.and((root, query, cb) -> cb.equal(root.get("team").get("id"), myTeamId));
        }
        if (search != null && !search.isBlank()) {
            String pattern = "%" + search.trim().toLowerCase() + "%";
            spec = spec.and((root, query, cb) -> cb.or(
                    cb.like(cb.lower(root.get("title")), pattern),
                    cb.like(cb.lower(root.get("description")), pattern)));
        }
        if (status != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("status"), status));
        }
        if (priority != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("priority"), priority));
        }
        if (teamId != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("team").get("id"), teamId));
        }
        if (assigneeId != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("assignee").get("id"), assigneeId));
        }

        return ticketRepository.findAll(spec, pageable).map(this::toDto);
    }

    public TicketDto getTicket(Long id) {
        return toDto(findTicketInScope(id));
    }

    @Transactional
    public TicketDto createTicket(CreateTicketRequest request) {
        User me = currentUserService.getCurrentUser();

        Team team;
        if (currentUserService.hasRole(CurrentUserService.SUPER_USER)) {
            if (request.teamId() == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "teamId is required");
            }
            team = teamRepository.findByIdAndDeletedAtIsNull(request.teamId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Team not found"));
        } else {
            team = me.getTeam();
            if (request.teamId() != null && !request.teamId().equals(team.getId())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only create tickets for your team");
            }
        }

        Ticket ticket = new Ticket();
        ticket.setTitle(request.title().trim());
        ticket.setDescription(request.description().trim());
        ticket.setPriority(request.priority());
        ticket.setTeam(team);
        ticket.setCreator(me);
        ticketRepository.saveAndFlush(ticket);

        return toDto(ticket);
    }

    @Transactional
    public TicketDto updateTicket(Long id, UpdateTicketRequest request) {
        Ticket ticket = findTicketInScope(id);
        ticket.setTitle(request.title().trim());
        ticket.setDescription(request.description().trim());
        ticket.setPriority(request.priority());
        ticketRepository.saveAndFlush(ticket);
        return toDto(ticket);
    }

    @Transactional
    public TicketDto changeStatus(Long id, TicketStatus newStatus) {
        Ticket ticket = findTicketInScope(id);
        TicketStatus current = ticket.getStatus();

        boolean allowed = (current == TicketStatus.OPEN && newStatus == TicketStatus.IN_PROGRESS)
                || (current == TicketStatus.IN_PROGRESS && newStatus == TicketStatus.DONE)
                || (current == TicketStatus.DONE && newStatus == TicketStatus.IN_PROGRESS);
        if (!allowed) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Cannot change status from " + current + " to " + newStatus);
        }
        if (newStatus == TicketStatus.IN_PROGRESS && ticket.getAssignee() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Assign an agent before starting the ticket");
        }

        ticket.setStatus(newStatus);
        ticketRepository.saveAndFlush(ticket);
        return toDto(ticket);
    }

    @Transactional
    public TicketDto assignTicket(Long id, Long agentId) {
        Ticket ticket = findTicketInScope(id);
        User me = currentUserService.getCurrentUser();

        if (currentUserService.hasRole(CurrentUserService.AGENT)) {
            if (!agentId.equals(me.getId())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "An agent can only assign a ticket to himself");
            }
            if (ticket.getAssignee() != null && !ticket.getAssignee().getId().equals(me.getId())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Ticket is already assigned");
            }
        }

        User agent = userRepository.findByIdAndDeletedAtIsNull(agentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        boolean isAgentOfTeam = agent.isActive()
                && agent.getAppRole() == AppRole.AGENT
                && agent.getTeam() != null
                && agent.getTeam().getId().equals(ticket.getTeam().getId());
        if (!isAgentOfTeam) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "The ticket can only be assigned to an active agent of its team");
        }

        ticket.setAssignee(agent);
        ticketRepository.saveAndFlush(ticket);
        return toDto(ticket);
    }

    @Transactional
    public void deleteTicket(Long id) {
        if (!currentUserService.hasPermission("tickets.delete")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You need the tickets.delete permission");
        }
        Ticket ticket = findTicketInScope(id);
        ticket.setDeletedAt(Instant.now());
        ticketRepository.saveAndFlush(ticket);
    }

    private Ticket findTicketInScope(Long id) {
        Ticket ticket = ticketRepository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Ticket not found"));

        if (!currentUserService.hasRole(CurrentUserService.SUPER_USER)) {
            Long myTeamId = currentUserService.getCurrentUser().getTeam().getId();
            if (!ticket.getTeam().getId().equals(myTeamId)) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You cannot access ticket " + id);
            }
        }
        return ticket;
    }

    private TicketDto toDto(Ticket ticket) {
        return new TicketDto(ticket.getId(), ticket.getTitle(), ticket.getDescription(),
                ticket.getStatus(), ticket.getPriority(),
                new TeamSummaryDto(ticket.getTeam().getId(), ticket.getTeam().getName()),
                toSummary(ticket.getCreator()), toSummary(ticket.getAssignee()),
                ticket.getCreatedAt(), ticket.getUpdatedAt());
    }

    private UserSummaryDto toSummary(User user) {
        return user == null ? null : new UserSummaryDto(user.getId(), user.getName());
    }
}
