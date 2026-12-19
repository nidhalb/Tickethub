package com.tickethub.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.tickethub.dto.TeamSummaryDto;
import com.tickethub.dto.TicketDto;
import com.tickethub.dto.UserSummaryDto;
import com.tickethub.entity.Ticket;
import com.tickethub.entity.TicketPriority;
import com.tickethub.entity.TicketStatus;
import com.tickethub.entity.User;
import com.tickethub.repository.TicketRepository;

@Service
@Transactional(readOnly = true)
public class TicketService {

    private final TicketRepository ticketRepository;
    private final CurrentUserService currentUserService;

    public TicketService(TicketRepository ticketRepository, CurrentUserService currentUserService) {
        this.ticketRepository = ticketRepository;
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
