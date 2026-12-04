package com.brunonegro.product_service.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

// The security chain lets every request through, so a controller method without @PreAuthorize would be public by accident
class ControllerSecurityTest {

    @Test
    void everyEndpointDeclaresItsAccessRule() throws Exception {
        ClassPathScanningCandidateComponentProvider scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(RestController.class));
        List<BeanDefinition> controllers = new ArrayList<>(scanner.findCandidateComponents("com.brunonegro.product_service"));
        assertFalse(controllers.isEmpty(), "no controllers found");

        List<String> withoutRule = new ArrayList<>();
        for (BeanDefinition controller : controllers) {
            Class<?> type = Class.forName(controller.getBeanClassName());
            for (Method method : type.getDeclaredMethods()) {
                if (AnnotatedElementUtils.hasAnnotation(method, RequestMapping.class)
                        && !method.isAnnotationPresent(PreAuthorize.class)) {
                    withoutRule.add(type.getSimpleName() + "." + method.getName());
                }
            }
        }
        assertTrue(withoutRule.isEmpty(), "Endpoints without @PreAuthorize: " + withoutRule);
    }
}
