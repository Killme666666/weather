package un.com.backend.config;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletRequestWrapper;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * 路径重写过滤器
 * 用于处理前端代理可能未正确去除 /backend 前缀的情况
 * 将 /backend/** 重写为 /**
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class PathRewriteFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        
        String requestURI = request.getRequestURI();
        // 检查是否以 /backend/ 开头
        if (requestURI.startsWith("/backend/")) {
            String newURI = requestURI.substring("/backend".length());
            
            HttpServletRequestWrapper wrapper = new HttpServletRequestWrapper(request) {
                @Override
                public String getRequestURI() {
                    return newURI;
                }

                @Override
                public String getServletPath() {
                    return newURI;
                }
            };
            filterChain.doFilter(wrapper, response);
        } else {
            filterChain.doFilter(request, response);
        }
    }
}
