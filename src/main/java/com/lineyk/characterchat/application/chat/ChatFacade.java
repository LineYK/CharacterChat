package com.lineyk.characterchat.application.chat;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.lineyk.characterchat.domain.chat.entity.Chat;
import com.lineyk.characterchat.domain.chat.entity.ChatMode;
import com.lineyk.characterchat.domain.chat.entity.ChatRoom;
import com.lineyk.characterchat.domain.chat.entity.Sender;
import com.lineyk.characterchat.domain.chat.dto.AffinityData;
import com.lineyk.characterchat.domain.chat.dto.ChatMessage;
import com.lineyk.characterchat.domain.chat.dto.ChatRequest;
import com.lineyk.characterchat.domain.chat.dto.DatingStartResponse;
import com.lineyk.characterchat.domain.chat.dto.EmotionData;
import com.lineyk.characterchat.domain.chat.dto.MessageSegment;
import com.lineyk.characterchat.domain.chat.event.ChatSavedEvent;
import com.lineyk.characterchat.domain.chat.service.ChatRoomService;
import com.lineyk.characterchat.domain.chat.service.ChatService;
import com.lineyk.characterchat.domain.chatcharacter.entity.ChatCharacter;
import com.lineyk.characterchat.domain.chatcharacter.repository.CharacterImageRepository;
import com.lineyk.characterchat.domain.user.entity.User;
import com.lineyk.characterchat.domain.wallet.service.WalletService;
import com.lineyk.characterchat.global.error.CustomException;
import com.lineyk.characterchat.global.error.ErrorCode;
import com.lineyk.characterchat.global.util.EmotionTagParser;
import com.lineyk.characterchat.global.util.ImageTagParser;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ChatFacade {

    private final ChatService chatService;
    private final ChatRoomService chatRoomService;
    private final WalletService walletService;
    private final CharacterImageRepository characterImageRepository;

    private final SimpMessagingTemplate messagingTemplate;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public ChatMessage sendUserMessage(ChatRequest request, UUID chatRoomId, User user) {
        log.info("sendUserMessage thread={}", Thread.currentThread().getName());
        ChatMessage saved = chatService.sendUserMessage(chatRoomId, user, request.message(), request.model());
        walletService.reserveCredits(user.getId(), request.model().getCost(), saved.chatId());
        messagingTemplate.convertAndSend("/sub/chat/" + chatRoomId, saved);

        // 채팅 저장 후 이벤트 발행
        eventPublisher.publishEvent(new ChatSavedEvent(
                saved.chatId(),
                chatRoomId,
                user.getId(),
                request.model()));
        return saved;
    }

    public List<ChatMessage> getChatMessages(UUID chatRoomId, User user, ChatMode mode) {
        List<Chat> chats = chatService.getChatMessages(chatRoomId, user, mode);

        Map<String, String> tagToUrlMap = (mode == ChatMode.DATING)
                ? Map.of()
                : ImageTagParser.buildTagToImageUrlMap(characterImageRepository.findByChatRoomId(chatRoomId));

        return chats.stream()
                .map(chat -> {
                    if (chat.getSenderType() != Sender.CHARACTER) {
                        return ChatMessage.from(chat);
                    }
                    if (chat.getMode() == ChatMode.DATING) {
                        EmotionData emotion = EmotionTagParser.parse(chat.getMessage());
                        return ChatMessage.fromAi(chat, emotion);
                    }
                    List<MessageSegment> segments = ImageTagParser.parse(chat.getMessage(), tagToUrlMap);
                    return ChatMessage.fromAi(chat, segments);
                }).toList();
    }

    public AffinityData getAffinity(UUID chatRoomId, User user) {
        ChatRoom chatRoom = chatRoomService.findChatRoomWithAuth(chatRoomId, user);
        ChatCharacter chatCharacter = chatRoom.getChatCharacter();

        boolean datingAvailable = chatCharacter.isDatingEnabled() && chatRoom.isDatingAvailable();

        return new AffinityData(
                chatRoom.getAffinityScore(),
                chatRoom.getNextThreshold(),
                datingAvailable);
    }

    @Transactional
    public DatingStartResponse startDating(UUID chatRoomId, User user) {
        ChatRoom chatRoom = chatRoomService.findChatRoomWithAuth(chatRoomId, user);
        ChatCharacter chatCharacter = chatRoom.getChatCharacter();
        if (!chatCharacter.isDatingEnabled() || !chatRoom.isDatingAvailable()
                || chatCharacter.getVrmModelUrl() == null) {
            throw new CustomException(ErrorCode.DATING_NOT_AVAILABLE);
        }
        chatRoom.startDating();
        return DatingStartResponse.of(chatRoom);
    }

    @Transactional
    public void endDating(UUID chatRoomId, User user) {
        ChatRoom chatRoom = chatRoomService.findChatRoomWithAuth(chatRoomId, user);
        chatRoom.endDating();
    }

}
