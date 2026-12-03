package com.teamup.service;

import com.teamup.domain.Match;
import com.teamup.domain.Message;
import com.teamup.domain.Profile;
import com.teamup.dto.SwipeMatchChatDtos.ChatMessageDto;
import com.teamup.repository.MatchRepository;
import com.teamup.repository.MessageRepository;
import com.teamup.repository.ProfileRepository;
import com.teamup.repository.UserBlockRepository;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ChatService {

    private final MatchRepository matchRepository;
    private final MessageRepository messageRepository;
    private final ProfileRepository profileRepository;
    private final UserBlockRepository blockRepository;
    private final SimpMessagingTemplate messagingTemplate;

    public ChatService(
        MatchRepository matchRepository,
        MessageRepository messageRepository,
        ProfileRepository profileRepository,
        UserBlockRepository blockRepository,
        SimpMessagingTemplate messagingTemplate
    ) {
        this.matchRepository = matchRepository;
        this.messageRepository = messageRepository;
        this.profileRepository = profileRepository;
        this.blockRepository = blockRepository;
        this.messagingTemplate = messagingTemplate;
    }

    @Transactional(readOnly = true)
    public List<ChatMessageDto> getMessages(Long matchId, Long requesterId) {
        Match match = validateAccess(matchId, requesterId);
        List<Message> messages = messageRepository.findByMatchIdOrderBySentAtAscIdAsc(match.getId());
        Map<Long, Profile> profiles = profileRepository.findByUserIdIn(Set.of(match.getUserLowId(), match.getUserHighId()))
            .stream()
            .collect(Collectors.toMap(Profile::getUserId, Function.identity()));

        return messages.stream()
            .map(m -> new ChatMessageDto(
                m.getId(),
                m.getMatchId(),
                m.getSenderId(),
                profiles.containsKey(m.getSenderId()) ? profiles.get(m.getSenderId()).getFullName() : "User #" + m.getSenderId(),
                m.getContent(),
                m.getSentAt()
            ))
            .toList();
    }

    @Transactional
    public ChatMessageDto sendMessage(Long matchId, Long senderId, String content) {
        if (content == null || content.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Message content cannot be blank");
        }
        Match match = validateAccess(matchId, senderId);
        Message saved = messageRepository.save(new Message(match.getId(), senderId, content.trim()));
        String senderName = profileRepository.findById(senderId)
            .map(Profile::getFullName)
            .orElse("User #" + senderId);

        ChatMessageDto dto = new ChatMessageDto(
            saved.getId(),
            saved.getMatchId(),
            saved.getSenderId(),
            senderName,
            saved.getContent(),
            saved.getSentAt()
        );
        messagingTemplate.convertAndSend("/topic/matches/" + matchId, dto);
        return dto;
    }

    private Match validateAccess(Long matchId, Long userId) {
        Match match = matchRepository.findById(matchId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Match not found"));
        if (!match.involves(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You do not belong to this match");
        }
        if (!match.isActive()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This match is no longer active");
        }
        Long otherUserId = match.getOtherUserId(userId);
        if (blockRepository.isBlockedEitherWay(userId, otherUserId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Messaging is disabled due to a user block");
        }
        return match;
    }
}

