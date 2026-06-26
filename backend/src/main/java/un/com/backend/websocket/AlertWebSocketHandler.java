package un.com.backend.websocket;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 告警 WebSocket 推送
 * 端点: ws://server/ws/alerts
 * 消息类型: ALERT_NEW, ALERT_UPDATE, ALERT_CANCEL, EARTHQUAKE_NEW, TYPHOON_UPDATE
 */
@Slf4j
@Component
public class AlertWebSocketHandler extends TextWebSocketHandler {

    /** 所有活跃会话 */
    private static final Map<String, WebSocketSession> sessions = new ConcurrentHashMap<>();

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        sessions.put(session.getId(), session);
        log.info("[WebSocket] 客户端连接: {}, 当前连接数: {}", session.getId(), sessions.size());
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        sessions.remove(session.getId());
        log.info("[WebSocket] 客户端断开: {}, 当前连接数: {}", session.getId(), sessions.size());
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        // 客户端可通过 WebSocket 发送 ping，服务端回复 pong
        String payload = message.getPayload();
        if ("ping".equals(payload)) {
            try {
                session.sendMessage(new TextMessage("pong"));
            } catch (IOException ignored) {}
        }
    }

    /**
     * 广播告警消息给所有连接的客户端
     */
    public void broadcast(String type, Object data) {
        JSONObject msg = new JSONObject();
        msg.put("type", type);  // ALERT_NEW | ALERT_UPDATE | ALERT_CANCEL | EARTHQUAKE_NEW | TYPHOON_UPDATE
        msg.put("data", data);
        msg.put("timestamp", System.currentTimeMillis());

        String text = msg.toJSONString();
        TextMessage message = new TextMessage(text);

        for (WebSocketSession session : sessions.values()) {
            if (session.isOpen()) {
                try {
                    synchronized (session) {
                        session.sendMessage(message);
                    }
                } catch (IOException e) {
                    log.error("[WebSocket] 发送失败: {}", e.getMessage());
                }
            }
        }
    }

    public int getConnectionCount() {
        return sessions.size();
    }
}
