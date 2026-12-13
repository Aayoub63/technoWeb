package fr.donetvous.support;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** Base des tests d'intégration : application complète, H2, MockMvc avec la sécurité réelle. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(Jeu.class)
public abstract class TestIntegration {

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected Jeu jeu;
}
