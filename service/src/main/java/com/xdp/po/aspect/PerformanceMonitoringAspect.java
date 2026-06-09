//package com.xdp.po.aspect;
//
//import com.xdp.po.utils.ApplicationConstants;
//import io.opentelemetry.api.trace.Span;
//import io.opentelemetry.api.trace.StatusCode;
//import io.opentelemetry.api.trace.Tracer;
//import lombok.RequiredArgsConstructor;
//import lombok.experimental.FieldDefaults;
//import lombok.extern.slf4j.Slf4j;
//import org.aspectj.lang.ProceedingJoinPoint;
//import org.aspectj.lang.annotation.Around;
//import org.aspectj.lang.annotation.Aspect;
//import org.aspectj.lang.reflect.MethodSignature;
//import org.slf4j.Logger;
//import org.slf4j.LoggerFactory;
//import org.springframework.stereotype.Component;
//
//@Aspect
//@Component
//@Slf4j
//@RequiredArgsConstructor
//@FieldDefaults(level = lombok.AccessLevel.PRIVATE)
//public class PerformanceMonitoringAspect {
//
//    static Logger LOGGER = LoggerFactory.getLogger(PerformanceMonitoringAspect.class);
//
//    final Tracer tracer;
//
//    @Around("@within(org.springframework.web.bind.annotation.RestController)")
//    public Object traceAPI(ProceedingJoinPoint joinPoint) throws Throwable {
//        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
//        String methodName = signature.getMethod().getName();
//        String className = signature.getDeclaringType().getSimpleName();
//        String spanName = className + ApplicationConstants.Symbol.DOT.getValue() + methodName;
//
//        Span span = tracer.spanBuilder(spanName)
//                .setAttribute("class", className)
//                .setAttribute("method", methodName)
//                .startSpan();
//
//        long startTime = 0;
//        if (LOGGER.isInfoEnabled()) {
//            startTime = System.currentTimeMillis();
//        }
//
//        try {
//            Object result = joinPoint.proceed();
//
//            if (startTime > 0) {
//                long durationMs = System.currentTimeMillis() - startTime;
//                double durationSeconds = durationMs / 1000.0;
//                span.setAttribute("duration_seconds", durationSeconds);
//
//                LOGGER.info("---> PerformanceMonitoringAspect ---> Hàm {}.{} thực thi trong {} giây", className, methodName, durationSeconds);
//            }
//
//            span.setStatus(StatusCode.OK);
//            return result;
//
//        } catch (Exception e) {
//            span.setStatus(StatusCode.ERROR, e.getMessage());
//            span.setAttribute("error", true);
//            span.setAttribute("error.message", e.getMessage());
//            LOGGER.error("---> PerformanceMonitoringAspect ---> Đã xảy ra lỗi trong {}.{}: {}", className, methodName, e.getMessage(), e);
//            throw e;
//        } finally {
//            span.end();
//        }
//    }
//
//}
