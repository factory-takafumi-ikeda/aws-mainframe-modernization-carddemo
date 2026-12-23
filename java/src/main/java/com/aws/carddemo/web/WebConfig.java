package com.aws.carddemo.web;

import com.aws.carddemo.cics.Region;
import com.aws.carddemo.cobol.CobolClock;
import com.aws.carddemo.db.Database;
import com.aws.carddemo.db.JobRunner;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;
import javax.sql.DataSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.filter.OncePerRequestFilter;

@Configuration(proxyBeanMethods = false)
class WebConfig {

    @Bean
    CobolClock cobolClock() {
        return CobolClock.system();
    }

    @Bean
    JobRunner jobRunner(DataSource dataSource, CobolClock clock) throws SQLException {
        Database.prepare(dataSource);
        return new JobRunner(dataSource, clock);
    }

    @Bean
    Region region(CobolClock clock, JobQueue jobs) {
        return new Region(clock, jobs::submit);
    }

    /** Screens hold card and customer data, and passwords as on the original terminal: no caches, no frames. */
    @Bean
    OncePerRequestFilter responseHeaders() {
        return new OncePerRequestFilter() {
            @Override
            protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
                    throws ServletException, IOException {
                response.setHeader("Cache-Control", "no-store");
                response.setHeader("X-Content-Type-Options", "nosniff");
                response.setHeader("Referrer-Policy", "same-origin");
                response.setHeader("Content-Security-Policy",
                        "default-src 'self'; style-src 'self' 'unsafe-inline'; frame-ancestors 'none'; form-action 'self'; base-uri 'none'");
                chain.doFilter(request, response);
            }
        };
    }
}
