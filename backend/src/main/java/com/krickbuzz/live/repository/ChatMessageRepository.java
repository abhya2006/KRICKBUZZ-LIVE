package com.krickbuzz.live.repository;

import com.krickbuzz.live.entity.ChatMessage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, UUID> {

    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"user", "match"})
    List<ChatMessage> findTop50ByMatchIdOrderByCreatedAtDescIdDesc(UUID matchId);

    /** Messages posted in the global lobby (no match attached). */
    List<ChatMessage> findByMatchIsNullOrderByCreatedAtAsc();

    /** Messages posted in a specific match room. */
    List<ChatMessage> findByMatchIdOrderByCreatedAtAsc(UUID matchId);
}
