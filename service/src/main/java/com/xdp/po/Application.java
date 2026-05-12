package com.xdp.po;

import com.xdp.aot.build.BaseRuntimeHintRegister;
import com.xdp.lib.annotation.EnableStringTrim;
import com.xdp.lib.annotation.GlobalException;
import com.xdp.po.config.ScmPoProperties;
import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.ImportRuntimeHints;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.resilience.annotation.EnableResilientMethods;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication(scanBasePackages = {"com.xdp"})
@EnableResilientMethods
@EnableScheduling
@EnableStringTrim
@GlobalException
@EnableAsync
@EnableJpaRepositories({"com.xdp"})
@EntityScan(basePackages = {"com.xdp"})
@OpenAPIDefinition(info = @Info(title = "scm-po-service", version = "0.0.1", description = "SCM PO Service"))
@ImportRuntimeHints(BaseRuntimeHintRegister.class)
@EnableConfigurationProperties(ScmPoProperties.class)
public class Application {

    public static void main(String[] args) {
        SpringApplication.run(Application.class, args);
    }

}
