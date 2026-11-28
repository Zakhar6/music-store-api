package com.musicstore.api.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
public class RequestLoggingFilter extends OncePerRequestFilter {

    private static final Logger logger =
            LoggerFactory.getLogger(RequestLoggingFilter.class);

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain)
            throws ServletException, IOException {

        long startTime = System.nanoTime();

        try {
            filterChain.doFilter(request, response);

            long duration =
                    (System.nanoTime() - startTime) / 1_000_000;

            int status = response.getStatus();

            if (status >= 500) {
                logger.error("{} {} - Status: {} - Time: {} ms",
                        request.getMethod(),
                        request.getRequestURI(),
                        status,
                        duration);

            } else if (status >= 400) {
                logger.warn("{} {} - Status: {} - Time: {} ms",
                        request.getMethod(),
                        request.getRequestURI(),
                        status,
                        duration);

            } else {
                logger.info("{} {} - Status: {} - Time: {} ms",
                        request.getMethod(),
                        request.getRequestURI(),
                        status,
                        duration);
            }

        } catch (IOException | ServletException | RuntimeException e) {
            logger.error("Request failed: {} {}",
                    request.getMethod(),
                    request.getRequestURI(),
                    e);

            throw e;
        }
    }
}