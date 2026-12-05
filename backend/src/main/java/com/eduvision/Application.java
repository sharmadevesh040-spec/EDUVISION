package com.eduvision;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.web.servlet.ServletComponentScan;

/**
 * AR EduVision backend entry point.
 *
 * <p>{@code @ServletComponentScan} registers the classic portal's {@code @WebServlet}/{@code @WebFilter}
 * classes with the embedded Tomcat container (they run alongside the Spring MVC REST API).
 */
@SpringBootApplication
@ServletComponentScan
public class Application {

    public static void main(String[] args) {
        SpringApplication.run(Application.class, args);
    }
}