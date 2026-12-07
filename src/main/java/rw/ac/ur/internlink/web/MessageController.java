package rw.ac.ur.internlink.web;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import rw.ac.ur.internlink.dto.MiscDtos.MessageResponse;
import rw.ac.ur.internlink.dto.MiscDtos.SendMessageRequest;
import rw.ac.ur.internlink.dto.MiscDtos.ThreadResponse;
import rw.ac.ur.internlink.security.AuthUser;
import rw.ac.ur.internlink.service.MessageService;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/messages")
public class MessageController {

    private final MessageService messages;

    public MessageController(MessageService messages) {
        this.messages = messages;
    }

    @GetMapping("/threads")
    public List<ThreadResponse> threads(@AuthenticationPrincipal AuthUser me) {
        return messages.threads(me);
    }

    @GetMapping("/threads/{applicationId}/info")
    public ThreadResponse info(@AuthenticationPrincipal AuthUser me, @PathVariable Long applicationId) {
        return messages.threadInfo(me, applicationId);
    }

    @GetMapping("/threads/{applicationId}")
    public List<MessageResponse> list(@AuthenticationPrincipal AuthUser me, @PathVariable Long applicationId) {
        return messages.messages(me, applicationId);
    }

    @PostMapping("/threads/{applicationId}")
    @ResponseStatus(HttpStatus.CREATED)
    public MessageResponse send(@AuthenticationPrincipal AuthUser me, @PathVariable Long applicationId,
                                @Valid @RequestBody SendMessageRequest req) {
        return messages.send(me, applicationId, req.body());
    }

    @GetMapping("/unread-count")
    public Map<String, Long> unread(@AuthenticationPrincipal AuthUser me) {
        return Map.of("count", messages.unread(me));
    }
}
