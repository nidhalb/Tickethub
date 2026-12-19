package com.tickethub.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import com.tickethub.entity.Ticket;
import com.tickethub.entity.TicketStatus;

public interface TicketRepository extends JpaRepository<Ticket, Long>, JpaSpecificationExecutor<Ticket> {

    Optional<Ticket> findByIdAndDeletedAtIsNull(Long id);

    boolean existsByTeamIdAndDeletedAtIsNull(Long teamId);

    long countByTeamIdAndStatusAndDeletedAtIsNull(Long teamId, TicketStatus status);

    long countByTeamIdAndAssigneeIdAndDeletedAtIsNull(Long teamId, Long assigneeId);

    long countByDeletedAtIsNull();

    long countByStatusAndDeletedAtIsNull(TicketStatus status);

    long countByTeamIdAndDeletedAtIsNull(Long teamId);

    long countByAssigneeIdAndStatusAndDeletedAtIsNull(Long assigneeId, TicketStatus status);
}
