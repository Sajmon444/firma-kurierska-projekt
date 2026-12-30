package pl.edu.atar.firmakurierskaprojekt.config;

import org.kie.api.KieServices;
import org.kie.api.builder.KieBuilder;
import org.kie.api.builder.KieFileSystem;
import org.kie.api.builder.Message;
import org.kie.api.runtime.KieContainer;
import org.kie.internal.io.ResourceFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Konfiguracja silnika reguł Drools wczytująca pliki .drl z {@code classpath:rules/}.
 */
@Configuration
public class DroolsConfig {

    private static final String[] RULE_FILES = {
            "rules/wyjatki.drl",
            "rules/reklamacje.drl"
    };

    @Bean
    public KieContainer kieContainer() {
        KieServices kieServices = KieServices.Factory.get();
        KieFileSystem kieFileSystem = kieServices.newKieFileSystem();

        for (String ruleFile : RULE_FILES) {
            kieFileSystem.write(ResourceFactory.newClassPathResource(ruleFile));
        }

        KieBuilder kieBuilder = kieServices.newKieBuilder(kieFileSystem);
        kieBuilder.buildAll();

        if (kieBuilder.getResults().hasMessages(Message.Level.ERROR)) {
            throw new IllegalStateException("Błąd kompilacji reguł Drools: "
                    + kieBuilder.getResults().getMessages(Message.Level.ERROR));
        }

        return kieServices.newKieContainer(kieServices.getRepository().getDefaultReleaseId());
    }
}