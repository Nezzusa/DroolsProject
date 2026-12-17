package com.canwedate;

import com.canwedate.resources.ResourceRepository;
import com.canwedate.ui.DialogView;
import org.kie.api.KieServices;
import org.kie.api.runtime.KieContainer;
import org.kie.api.runtime.KieSession;

public class Main {

    private static final String RESOURCES_PATH = "/data/resources.xml";
    private static final String KSESSION_NAME = "ksession-rules";

    public static void main(String[] args) {
        ResourceRepository resources = new ResourceRepository(RESOURCES_PATH);
        DialogView view = new DialogView(resources);

        KieServices ks = KieServices.Factory.get();
        KieContainer kContainer = ks.getKieClasspathContainer();

        do {
            KieSession ksession = kContainer.newKieSession(KSESSION_NAME);
            try {
                view.beginSession(ksession::halt);
                ksession.setGlobal("ui", view);
                ksession.fireAllRules();
            } finally {
                ksession.dispose();
            }
        } while (view.shouldContinueRunning());
    }
}
