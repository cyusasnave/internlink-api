package rw.ac.ur.internlink.security;

import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;
import rw.ac.ur.internlink.domain.User;
import rw.ac.ur.internlink.repo.UserRepository;

import java.util.List;

/** Authenticates the STOMP CONNECT frame; the session's user name becomes the user id. */
@Component
public class WebSocketAuthInterceptor implements ChannelInterceptor {

    private final JwtService jwtService;
    private final UserRepository users;

    public WebSocketAuthInterceptor(JwtService jwtService, UserRepository users) {
        this.jwtService = jwtService;
        this.users = users;
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor != null && StompCommand.CONNECT.equals(accessor.getCommand())) {
            String header = accessor.getFirstNativeHeader("Authorization");
            String token = header != null && header.startsWith("Bearer ") ? header.substring(7) : header;
            User user = jwtService.parseUserId(token)
                    .flatMap(users::findById)
                    .filter(User::isEnabled)
                    .orElseThrow(() -> new MessagingException("Sign in again to receive live updates."));
            accessor.setUser(new UsernamePasswordAuthenticationToken(String.valueOf(user.getId()), null,
                    List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name()))));
        }
        return message;
    }
}
