
package com.healthrecords.service;

import com.healthrecords.dto.ChatMessageDTO;
import com.healthrecords.dto.ChatResponseDTO;
import com.healthrecords.model.ChatSession;
import com.healthrecords.model.ChatMessage;
import com.healthrecords.model.User;
import com.healthrecords.repository.ChatSessionRepository;
import com.healthrecords.repository.ChatMessageRepository;
import com.healthrecords.repository.UserRepository;
import com.healthrecords.repository.AppointmentRepository;
import com.healthrecords.model.Appointment;
import com.healthrecords.model.UserRole;
import com.healthrecords.exception.EntityNotFoundException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.stream.Collectors;
import java.util.Comparator;
import java.util.Locale;

@Service
public class ChatbotService {

    private static final Logger logger =
            LoggerFactory.getLogger(ChatbotService.class);

    private static final int GEMINI_MAX_ATTEMPTS = 3;
    private static final long GEMINI_BASE_DELAY_MS = 1000L;
    private static final long GEMINI_MAX_DELAY_MS = 5000L;

    @Autowired
    private ChatSessionRepository chatSessionRepository;

    @Autowired
    private ChatMessageRepository chatMessageRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AppointmentRepository appointmentRepository;

    @Autowired
    private RestTemplate restTemplate;

    @Autowired
    private MedicalKnowledgeService medicalKnowledgeService;

    @Value("${chatbot.api.url}")
    private String chatbotApiUrl;

    @Value("${chatbot.api.key:}")
    private String chatbotApiKey;

    @Value("${chatbot.api.model:gemini-3.8-flash}")
    private String chatbotApiModel;

    /**
     * Create a new chat session for a user.
     */
    @Transactional
    public ChatSession createChatSession(Long userId) {

        User user = userRepository.findById(userId)
                .orElseThrow(() ->
                        new EntityNotFoundException("User not found"));

        ChatSession chatSession = new ChatSession();
        chatSession.setUser(user);
        chatSession.setStartTime(LocalDateTime.now());
        chatSession.setActive(true);

        return chatSessionRepository.save(chatSession);
    }

    /**
     * Get all chat sessions for a user.
     */
    public List<ChatSession> getUserChatSessions(Long userId) {
        return chatSessionRepository.findByUserId(userId);
    }

    /**
     * Get a specific chat session with messages.
     */
    public ChatSession getChatSessionWithMessages(
            Long sessionId, Long userId) {

        ChatSession session = findSession(sessionId);
        assertSessionOwner(session, userId);

        return session;
    }

    /**
     * Process a user message and save the bot response.
     */
    @Transactional
    public ChatResponseDTO processUserMessage(
            Long sessionId,
            ChatMessageDTO messageDTO,
            Long userId) {

        ChatSession session = findSession(sessionId);
        assertSessionOwner(session, userId);

        if (!session.isActive()) {
            throw new IllegalStateException(
                    "This chat session has ended");
        }

        // Save the user's message.
        ChatMessage userMessage = new ChatMessage();
        userMessage.setChatSession(session);
        userMessage.setContent(messageDTO.getContent());
        userMessage.setSender("USER");
        userMessage.setTimestamp(LocalDateTime.now());

        chatMessageRepository.save(userMessage);

        // Get the chatbot response.
        String botResponse =
                getBotResponse(messageDTO.getContent(), userId, sessionId);

        // Save the chatbot response.
        ChatMessage botMessage = new ChatMessage();
        botMessage.setChatSession(session);
        botMessage.setContent(botResponse);
        botMessage.setSender("BOT");
        botMessage.setTimestamp(LocalDateTime.now());

        chatMessageRepository.save(botMessage);

        // Update the session activity time.
        session.setLastActivityTime(LocalDateTime.now());
        chatSessionRepository.save(session);

        return new ChatResponseDTO(
                botResponse,
                botMessage.getTimestamp());
    }

    /**
     * Get a response from the medical knowledge service
     * or Google Gemini.
     */
    private String getBotResponse(String userMessage, Long userId, Long sessionId) {

        try {
            if (userMessage == null || userMessage.isBlank()) {
                return "Please enter a message.";
            }

            AppointmentQuery appointmentQuery = classifyAppointmentQuery(userMessage, sessionId);
            if (appointmentQuery != null) {
                return getAppointmentSummary(userId, appointmentQuery);
            }

            // Never let the language model claim that it created a booking.
            // The current release creates appointments through the authenticated
            // appointment form/API, where backend validation is enforced.
            if (isBookingIntent(userMessage)) {
                return "I can help you prepare an appointment request, but booking directly "
                        + "inside chat is not enabled yet. Please open Appointments, choose "
                        + "New Appointment, select a doctor and future date/time, and submit. "
                        + "Your request is not booked until the application confirms it. "
                        + "Patient requests remain pending until the doctor approves them.";
            }

            // Send recent messages as context so short follow-ups are understood.
            return getGeminiResponse(userMessage, sessionId);

        } catch (Exception e) {
            logger.error("Error while processing chatbot message", e);
            return "I'm sorry, I'm having trouble processing your request right now. Please try again later.";
        }
    }

    private boolean isBookingIntent(String message) {
        String normalized = message.toLowerCase(Locale.ROOT);
        return normalized.contains("book an appointment")
                || normalized.contains("book appointment")
                || normalized.contains("schedule an appointment")
                || normalized.contains("schedule appointment")
                || normalized.contains("make an appointment")
                || normalized.contains("create an appointment");
    }

    private enum AppointmentFilter {
        COMPLETED, PENDING, APPROVED, CANCELLED, UPCOMING, TODAY, ALL, ACTIVE, ALL_STATUS_COUNTS
    }

    private record AppointmentQuery(AppointmentFilter filter, boolean countOnly) {}

    /**
     * Detect appointment-history questions that must be answered from the
     * authenticated user's database records, not guessed by the language model.
     */
    private AppointmentQuery classifyAppointmentQuery(String message, Long sessionId) {
        String normalized = message.toLowerCase(Locale.ROOT);
        boolean mentionsAppointments = normalized.contains("appointment")
                || normalized.contains("appointments")
                || normalized.contains("consultation")
                || normalized.contains("consultations")
                || normalized.contains("visit")
                || normalized.contains("visits");

        // Understand explicit follow-ups such as "what about completed?" when
        // the recent user conversation was already about appointments.
        if (!mentionsAppointments && hasAppointmentContext(sessionId)
                && isAppointmentFollowUp(normalized)) {
            mentionsAppointments = true;
        }

        if (!mentionsAppointments) {
            return null;
        }

        boolean countOnly = normalized.contains("how many")
                || normalized.contains("number of")
                || normalized.contains("count")
                || normalized.contains("total");

        boolean asksAllFourStatuses = normalized.contains("pending")
                && normalized.contains("approved")
                && normalized.contains("completed")
                && (normalized.contains("cancelled") || normalized.contains("canceled"));

        AppointmentFilter filter;
        if (countOnly && asksAllFourStatuses) {
            filter = AppointmentFilter.ALL_STATUS_COUNTS;
        } else if (normalized.contains("completed") || normalized.contains("complete")
                || normalized.contains("finished") || normalized.contains("have i done")
                || normalized.contains("have i attended") || normalized.contains("attended")) {
            filter = AppointmentFilter.COMPLETED;
        } else if (normalized.contains("cancelled") || normalized.contains("canceled")) {
            filter = AppointmentFilter.CANCELLED;
        } else if (normalized.contains("pending") || normalized.contains("waiting for approval")
                || normalized.contains("awaiting approval")) {
            filter = AppointmentFilter.PENDING;
        } else if (normalized.contains("approved") || normalized.contains("confirmed")) {
            filter = AppointmentFilter.APPROVED;
        } else if (normalized.contains("upcoming") || normalized.contains("next appointment")) {
            filter = AppointmentFilter.UPCOMING;
        } else if (normalized.contains("today")) {
            filter = AppointmentFilter.TODAY;
        } else if (isAppointmentDetailsQuery(normalized)) {
            // A follow-up such as "give all details" refers to the status the
            // user just asked about, rather than asking Gemini to invent details.
            filter = findPreviousAppointmentFilter(sessionId);
            countOnly = false;
        } else if (normalized.contains("history") || normalized.contains("all appointments")
                || normalized.contains("ever") || normalized.contains("in total")
                || normalized.contains("past appointments") || normalized.contains("previous appointments")) {
            filter = AppointmentFilter.ALL;
        } else {
            // "How many appointments do I have?" means currently active bookings.
            filter = AppointmentFilter.ACTIVE;
        }

        return new AppointmentQuery(filter, countOnly);
    }

    private boolean hasAppointmentContext(Long sessionId) {
        List<ChatMessage> messages = chatMessageRepository
                .findByChatSessionIdOrderByTimestampAsc(sessionId);
        int lastPriorMessage = messages.size() - 2; // exclude the message currently being answered
        int firstMessage = Math.max(0, lastPriorMessage - 5);

        for (int i = lastPriorMessage; i >= firstMessage; i--) {
            ChatMessage previous = messages.get(i);
            if (!"USER".equalsIgnoreCase(previous.getSender())) {
                continue;
            }
            String text = previous.getContent().toLowerCase(Locale.ROOT);
            if (text.contains("appointment") || text.contains("appointments")
                    || text.contains("consultation") || text.contains("visit")) {
                return true;
            }
        }
        return false;
    }

    private boolean isAppointmentFollowUp(String message) {
        return message.contains("completed") || message.contains("complete")
                || message.contains("finished") || message.contains("attended")
                || message.contains("pending") || message.contains("approved")
                || message.contains("confirmed") || message.contains("cancelled")
                || message.contains("canceled") || message.contains("upcoming")
                || message.contains("today") || message.contains("how many")
                || message.contains("number of") || message.contains("count")
                || message.contains("history") || message.contains("show")
                || message.contains("list") || message.contains("what about")
                || message.contains("detail") || message.contains("more information")
                || message.contains("give all");
    }

    private boolean isAppointmentDetailsQuery(String message) {
        return message.contains("detail") || message.contains("more information")
                || message.contains("give all") || message.contains("show them")
                || message.equals("show") || message.equals("list them");
    }

    private AppointmentFilter findPreviousAppointmentFilter(Long sessionId) {
        List<ChatMessage> messages = chatMessageRepository
                .findByChatSessionIdOrderByTimestampAsc(sessionId);
        for (int i = messages.size() - 2; i >= 0; i--) {
            ChatMessage previous = messages.get(i);
            if (!"USER".equalsIgnoreCase(previous.getSender())) {
                continue;
            }
            String text = previous.getContent().toLowerCase(Locale.ROOT);
            if (!(text.contains("appointment") || text.contains("appointments")
                    || text.contains("consultation") || text.contains("visit")
                    || isAppointmentFollowUp(text))) {
                continue;
            }
            boolean allFour = text.contains("pending") && text.contains("approved")
                    && text.contains("completed")
                    && (text.contains("cancelled") || text.contains("canceled"));
            if (allFour) return AppointmentFilter.ALL;
            if (text.contains("completed") || text.contains("complete") || text.contains("attended"))
                return AppointmentFilter.COMPLETED;
            if (text.contains("cancelled") || text.contains("canceled"))
                return AppointmentFilter.CANCELLED;
            if (text.contains("pending")) return AppointmentFilter.PENDING;
            if (text.contains("approved") || text.contains("confirmed"))
                return AppointmentFilter.APPROVED;
            if (text.contains("upcoming")) return AppointmentFilter.UPCOMING;
            if (text.contains("today")) return AppointmentFilter.TODAY;
            if (text.contains("history") || text.contains("all appointments"))
                return AppointmentFilter.ALL;
        }
        return AppointmentFilter.ALL;
    }

    private String getAppointmentSummary(Long userId, AppointmentQuery query) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new EntityNotFoundException("User not found"));

        List<Appointment> appointments;
        if (user.getRole() == UserRole.ROLE_DOCTOR) {
            appointments = appointmentRepository.findByDoctor(user);
        } else if (user.getRole() == UserRole.ROLE_PATIENT) {
            appointments = appointmentRepository.findByPatient(user);
        } else if (user.getRole() == UserRole.ROLE_ADMIN) {
            appointments = appointmentRepository.findAll();
        } else {
            return "I can't access appointment information for this account.";
        }

        LocalDate today = LocalDate.now();
        LocalDateTime now = LocalDateTime.now();
        List<Appointment> filtered = appointments.stream()
                .filter(a -> matchesAppointmentFilter(a, query.filter(), today, now))
                .sorted(Comparator.comparing(Appointment::getAppointmentDateTime))
                .toList();

        String label = switch (query.filter()) {
            case COMPLETED -> "completed";
            case PENDING -> "pending";
            case APPROVED -> "approved";
            case CANCELLED -> "cancelled";
            case UPCOMING -> "upcoming";
            case TODAY -> "scheduled for today";
            case ALL -> "in your appointment history";
            case ACTIVE -> "active";
            case ALL_STATUS_COUNTS -> "all";
        };

        if (query.filter() == AppointmentFilter.ALL_STATUS_COUNTS && query.countOnly()) {
            long pending = appointments.stream().filter(a -> a.getStatus() == Appointment.AppointmentStatus.PENDING).count();
            long approved = appointments.stream().filter(a -> a.getStatus() == Appointment.AppointmentStatus.APPROVED).count();
            long completed = appointments.stream().filter(a -> a.getStatus() == Appointment.AppointmentStatus.COMPLETED).count();
            long cancelled = appointments.stream().filter(a -> a.getStatus() == Appointment.AppointmentStatus.CANCELLED).count();
            return "Your appointment counts are:\n"
                    + "- Pending: " + pending + "\n"
                    + "- Approved: " + approved + "\n"
                    + "- Completed: " + completed + "\n"
                    + "- Cancelled: " + cancelled + "\n"
                    + "- Total: " + appointments.size();
        }

        if (query.countOnly()) {
            return "You have " + filtered.size() + " " + label + " appointment(s).";
        }

        if (filtered.isEmpty()) {
            return "You have no " + label + " appointments.";
        }

        StringBuilder answer = new StringBuilder("You have ")
                .append(filtered.size()).append(" ").append(label).append(" appointment(s):");
        for (Appointment appointment : filtered) {
            answer.append("\n- ")
                    .append(appointment.getAppointmentDateTime().toString().replace('T', ' '))
                    .append(" — ").append(appointment.getTitle())
                    .append(" [").append(appointment.getStatus()).append("]");
            if (user.getRole() == UserRole.ROLE_PATIENT && appointment.getDoctor() != null) {
                answer.append(" — Doctor: Dr. ")
                        .append(appointment.getDoctor().getFirstName()).append(" ")
                        .append(appointment.getDoctor().getLastName());
            } else if (user.getRole() == UserRole.ROLE_DOCTOR && appointment.getPatient() != null) {
                answer.append(" — Patient: ")
                        .append(appointment.getPatient().getFirstName()).append(" ")
                        .append(appointment.getPatient().getLastName());
            } else if (user.getRole() == UserRole.ROLE_ADMIN) {
                if (appointment.getPatient() != null) {
                    answer.append(" — Patient: ")
                            .append(appointment.getPatient().getFirstName()).append(" ")
                            .append(appointment.getPatient().getLastName());
                }
                if (appointment.getDoctor() != null) {
                    answer.append(" — Doctor: Dr. ")
                            .append(appointment.getDoctor().getFirstName()).append(" ")
                            .append(appointment.getDoctor().getLastName());
                }
            }
        }
        return answer.toString();
    }

    private boolean matchesAppointmentFilter(
            Appointment appointment, AppointmentFilter filter,
            LocalDate today, LocalDateTime now) {

        if (appointment.getAppointmentDateTime() == null || appointment.getStatus() == null) {
            return false;
        }

        return switch (filter) {
            case COMPLETED -> appointment.getStatus() == Appointment.AppointmentStatus.COMPLETED;
            case PENDING -> appointment.getStatus() == Appointment.AppointmentStatus.PENDING;
            case APPROVED -> appointment.getStatus() == Appointment.AppointmentStatus.APPROVED;
            case CANCELLED -> appointment.getStatus() == Appointment.AppointmentStatus.CANCELLED;
            case UPCOMING -> appointment.getAppointmentDateTime().isAfter(now)
                    && (appointment.getStatus() == Appointment.AppointmentStatus.PENDING
                    || appointment.getStatus() == Appointment.AppointmentStatus.APPROVED);
            case TODAY -> appointment.getAppointmentDateTime().toLocalDate().equals(today)
                    && appointment.getStatus() != Appointment.AppointmentStatus.CANCELLED;
            case ALL -> true;
            case ACTIVE -> appointment.getStatus() == Appointment.AppointmentStatus.PENDING
                    || appointment.getStatus() == Appointment.AppointmentStatus.APPROVED;
            case ALL_STATUS_COUNTS -> true;
        };
    }

    /**
     * Send a request to Google's recommended Interactions API.
     * The API key is sent only in the x-goog-api-key header.
     */
    private String getGeminiResponse(String userMessage, Long sessionId) {

        if (chatbotApiUrl == null || chatbotApiUrl.isBlank()) {
            logger.error("Gemini API URL is missing");
            return "The chatbot API endpoint is not configured.";
        }

        if (chatbotApiKey == null || chatbotApiKey.isBlank()) {
            logger.error("Gemini API key is missing");
            return "The chatbot API key is not configured.";
        }

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("x-goog-api-key", chatbotApiKey);
        headers.set("Api-Revision", "2026-05-20");

        String systemInstruction =
                "You are MediConnect's friendly healthcare information assistant. " +
                "Answer clearly, practically, and in simple language. " +
                "For health questions, provide general educational information only. " +
                "Never diagnose, prescribe, or claim certainty. Do not recommend a " +
                "specific medicine or dose for an individual; advise checking with a " +
                "qualified clinician or pharmacist. Mention urgent warning signs when relevant. " +
                "If key details are missing, ask a concise clarifying question. " +
                "Do not invent facts, citations, or access to user records. " +
                "Use the supplied conversation history for follow-up messages. " +
                "If appointment details from MediConnect are supplied, answer only from those details. " +
                "Do not ask for unnecessary identifying information.";

        Map<String, Object> generationConfig = new HashMap<>();
        generationConfig.put("thinking_level", "low");
        generationConfig.put("max_output_tokens", 512);

        Map<String, Object> requestBody = new HashMap<>();
        requestBody.put("model", chatbotApiModel);
        requestBody.put("input", buildConversationInput(sessionId));
        requestBody.put("system_instruction", systemInstruction);
        requestBody.put("generation_config", generationConfig);
        requestBody.put("store", false);

        HttpEntity<Map<String, Object>> request = new HttpEntity<>(requestBody, headers);

        for (int attempt = 1; attempt <= GEMINI_MAX_ATTEMPTS; attempt++) {
            try {
                Map<?, ?> response = restTemplate.postForObject(chatbotApiUrl, request, Map.class);
                return extractGeminiResponse(response);

            } catch (RestClientResponseException e) {
                int status = e.getStatusCode().value();
                if (isRetryableStatus(status) && attempt < GEMINI_MAX_ATTEMPTS) {
                    long delay = getRetryDelay(e, attempt);
                    logger.warn("Gemini returned HTTP {}. Retry {}/{} in {} ms.",
                            status, attempt + 1, GEMINI_MAX_ATTEMPTS, delay);
                    if (!waitBeforeRetry(delay)) {
                        return "The AI assistant request was interrupted. Please try again.";
                    }
                    continue;
                }

                logger.error("Gemini API failed with HTTP status {}. Provider response: {}",
                        status, truncate(e.getResponseBodyAsString(), 1000));
                return "I'm unable to connect to the AI assistant right now. Please try again later.";

            } catch (ResourceAccessException e) {
                if (attempt < GEMINI_MAX_ATTEMPTS) {
                    long delay = getExponentialDelay(attempt);
                    logger.warn("Temporary Gemini connection failure. Retry {}/{} in {} ms.",
                            attempt + 1, GEMINI_MAX_ATTEMPTS, delay);
                    if (!waitBeforeRetry(delay)) {
                        return "The AI assistant request was interrupted. Please try again.";
                    }
                    continue;
                }
                logger.error("Gemini connection failed after {} attempts.", GEMINI_MAX_ATTEMPTS, e);
                return "The AI assistant is temporarily unavailable. Please check your connection and try again.";

            } catch (Exception e) {
                logger.error("Gemini API request failed", e);
                return "I'm unable to connect to the AI assistant right now. Please try again later.";
            }
        }

        return "The AI assistant is temporarily unavailable. Please try again later.";
    }

    private boolean isRetryableStatus(int status) {
        return status == 429 || status == 500 || status == 502
                || status == 503 || status == 504;
    }

    private long getRetryDelay(RestClientResponseException exception, int attempt) {
        HttpHeaders responseHeaders = exception.getResponseHeaders();
        if (responseHeaders != null) {
            String retryAfter = responseHeaders.getFirst("Retry-After");
            if (retryAfter != null) {
                try {
                    long seconds = Long.parseLong(retryAfter.trim());
                    return Math.min(Math.max(seconds * 1000L, 0L), GEMINI_MAX_DELAY_MS);
                } catch (NumberFormatException ignored) {
                    // Fall back to exponential backoff for non-numeric Retry-After values.
                }
            }
        }
        return getExponentialDelay(attempt);
    }

    private long getExponentialDelay(int attempt) {
        long delay = GEMINI_BASE_DELAY_MS * (1L << (attempt - 1));
        return Math.min(delay, GEMINI_MAX_DELAY_MS);
    }

    private boolean waitBeforeRetry(long delay) {
        try {
            Thread.sleep(delay);
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            logger.warn("Gemini retry wait was interrupted.");
            return false;
        }
    }

    private String truncate(String value, int maxLength) {
        if (value == null) {
            return "";
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength) + "...";
    }

    /**
     * Include a short, session-scoped conversation window. Chat sessions are
     * ownership-checked by the controller/service before this method is called.
     */
    private String buildConversationInput(Long sessionId) {
        List<ChatMessage> messages = chatMessageRepository
                .findByChatSessionIdOrderByTimestampAsc(sessionId);
        int start = Math.max(0, messages.size() - 10);
        StringBuilder input = new StringBuilder();

        for (int i = start; i < messages.size(); i++) {
            ChatMessage message = messages.get(i);
            input.append("USER".equalsIgnoreCase(message.getSender()) ? "User: " : "MediConnect: ")
                    .append(message.getContent()).append("\n");
        }
        return input.toString();
    }

    /**
     * Extract text from the Interactions API response.
     * The REST response contains model_output steps with text content.
     */
    private String extractGeminiResponse(Map<?, ?> response) {

        if (response == null) {
            logger.error("Gemini returned an empty response");
            return "I couldn't generate a response. Please try again.";
        }

        Object stepsObject = response.get("steps");
        if (stepsObject instanceof List<?> steps) {
            StringBuilder answer = new StringBuilder();

            for (Object stepObject : steps) {
                if (!(stepObject instanceof Map<?, ?> step)) {
                    continue;
                }

                if (!"model_output".equals(step.get("type"))) {
                    continue;
                }

                Object contentObject = step.get("content");
                if (!(contentObject instanceof List<?> contentItems)) {
                    continue;
                }

                for (Object contentItem : contentItems) {
                    if (contentItem instanceof Map<?, ?> content
                            && "text".equals(content.get("type"))
                            && content.get("text") instanceof String text) {
                        answer.append(text);
                    }
                }
            }

            String result = answer.toString().trim();
            if (!result.isEmpty()) {
                return result;
            }
        }

        // Keep compatibility with responses that expose a convenience output_text field.
        Object outputText = response.get("output_text");
        if (outputText instanceof String text && !text.isBlank()) {
            return text.trim();
        }

        logger.error(
                "Gemini response did not contain model output text. Status: {}",
                response.get("status"));

        return "I couldn't generate a response. Please try again.";
    }

    /**
     * Check whether a message is a medical query.
     */
    private boolean isMedicalQuery(String message) {

        String[] medicalKeywords = {
            "symptom", "disease", "condition", "treatment",
            "medicine", "diagnosis", "health", "medical",
            "doctor", "hospital", "clinic", "prescription",
            "pain", "fever", "cough", "headache", "allergy",
            "infection", "diabetes", "cancer", "heart",
            "blood", "pressure", "cholesterol", "vaccine",
            "prevention", "diet", "exercise", "nutrition"
        };

        String lowerMessage = message.toLowerCase();

        for (String keyword : medicalKeywords) {

            if (lowerMessage.contains(keyword)) {
                return true;
            }
        }

        return lowerMessage.contains("what is")
                && (lowerMessage.contains("health")
                || lowerMessage.contains("medical"));
    }

    /**
     * Format medical knowledge service results.
     */
    private String formatMedicalResponse(
            Map<String, Object> medicalInfo,
            String query) {

        if (medicalInfo == null || medicalInfo.containsKey("error")) {

            return "I'm sorry, I couldn't find reliable information " +
                    "about that. Please consult a healthcare " +
                    "professional for accurate advice.";
        }

        StringBuilder response = new StringBuilder();

        response.append("Here's what I found about \"")
                .append(query)
                .append("\":\n\n");

        // MedlinePlus results.
        Object medlineObject = medicalInfo.get("medlinePlus");

        if (medlineObject instanceof Map<?, ?> medlinePlus) {

            Object resultsObject = medlinePlus.get("results");

            if (resultsObject instanceof List<?> results
                    && !results.isEmpty()) {

                Object firstObject = results.get(0);

                if (firstObject instanceof Map<?, ?> topResult) {

                    response.append("From MedlinePlus: ")
                            .append(topResult.get("title"))
                            .append("\n");

                    response.append(topResult.get("summary"))
                            .append("\n\n");
                }

                if (results.size() > 1) {

                    response.append("Additional information:\n");

                    for (int i = 1;
                         i < Math.min(3, results.size());
                         i++) {

                        Object item = results.get(i);

                        if (item instanceof Map<?, ?> result) {
                            response.append("- ")
                                    .append(result.get("title"))
                                    .append("\n");
                        }
                    }

                    response.append("\n");
                }
            }
        }

        // Health.gov results.
        Object healthObject = medicalInfo.get("healthGov");

        if (healthObject instanceof Map<?, ?> healthGov) {

            Object resultsObject = healthGov.get("results");

            if (resultsObject instanceof List<?> results
                    && !results.isEmpty()) {

                Object firstObject = results.get(0);

                if (firstObject instanceof Map<?, ?> topResult) {

                    response.append("From Health.gov: ")
                            .append(topResult.get("title"))
                            .append("\n");

                    response.append(topResult.get("description"))
                            .append("\n\n");
                }
            }
        }

        response.append(
                "DISCLAIMER: This information is for educational " +
                "purposes only and is not a substitute for " +
                "professional medical advice. Always consult a " +
                "qualified healthcare provider for medical advice, " +
                "diagnosis, or treatment.");

        return response.toString();
    }

    /**
     * End a chat session.
     */
    @Transactional
    public void endChatSession(Long sessionId, Long userId) {

        ChatSession session = findSession(sessionId);
        assertSessionOwner(session, userId);

        session.setActive(false);
        session.setEndTime(LocalDateTime.now());

        chatSessionRepository.save(session);
    }

    /**
     * Get chat history for a session.
     */
    public List<ChatMessageDTO> getChatHistory(
            Long sessionId, Long userId) {

        ChatSession session = findSession(sessionId);
        assertSessionOwner(session, userId);

        List<ChatMessage> messages =
                chatMessageRepository
                        .findByChatSessionIdOrderByTimestampAsc(
                                sessionId);

        return messages.stream()
                .map(message -> new ChatMessageDTO(
                        message.getId(),
                        message.getContent(),
                        message.getSender(),
                        message.getTimestamp()))
                .collect(Collectors.toList());
    }

    /**
     * Find a chat session.
     */
    private ChatSession findSession(Long sessionId) {

        return chatSessionRepository.findById(sessionId)
                .orElseThrow(() ->
                        new EntityNotFoundException(
                                "Chat session not found"));
    }

    /**
     * Verify that the session belongs to the logged-in user.
     */
    private void assertSessionOwner(
            ChatSession session, Long userId) {

        if (session.getUser() == null
                || !session.getUser().getId().equals(userId)) {

            throw new AccessDeniedException(
                    "You are not authorized to access this chat session");
        }
    }
}
