package com.healthrecords.service;

import com.healthrecords.model.ChatSession;
import com.healthrecords.model.User;
import com.healthrecords.repository.ChatSessionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ChatbotServiceAuthorizationTest {

    @Mock
    private ChatSessionRepository chatSessionRepository;

    @InjectMocks
    private ChatbotService chatbotService;

    @Test
    void userCannotReadAnotherUsersChatSession() {
        User owner = User.builder().id(10L).build();
        ChatSession session = new ChatSession();
        session.setId(50L);
        session.setUser(owner);
        when(chatSessionRepository.findById(50L)).thenReturn(Optional.of(session));

        assertThrows(AccessDeniedException.class,
                () -> chatbotService.getChatSessionWithMessages(50L, 11L));
    }
}
