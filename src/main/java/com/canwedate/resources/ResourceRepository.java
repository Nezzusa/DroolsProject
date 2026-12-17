package com.canwedate.resources;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

public class ResourceRepository {

    private final Map<String, String> uiTexts = new HashMap<>();
    private final Map<String, String> questions = new HashMap<>();
    private final Map<String, String> options = new HashMap<>();
    private final Map<String, String> verdictTexts = new HashMap<>();
    private final Map<String, String> verdictImages = new HashMap<>();

    public ResourceRepository(String resourcePath) {
        load(resourcePath);
    }

    private void load(String resourcePath) {
        try (InputStream is = getClass().getResourceAsStream(resourcePath)) {
            if (is == null) {
                throw new IllegalStateException("Resource file not found on classpath: " + resourcePath);
            }
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            DocumentBuilder builder = factory.newDocumentBuilder();
            Document doc = builder.parse(is);
            doc.getDocumentElement().normalize();

            readTagMap(doc, "entry", uiTexts);
            readTagMap(doc, "question", questions);
            readTagMap(doc, "option", options);

            NodeList verdictNodes = doc.getElementsByTagName("verdict");
            for (int i = 0; i < verdictNodes.getLength(); i++) {
                Element el = (Element) verdictNodes.item(i);
                String key = el.getAttribute("key");
                String image = el.getAttribute("image");
                String text = el.getTextContent().trim();
                verdictTexts.put(key, text);
                verdictImages.put(key, image);
            }
        } catch (Exception e) {
            throw new RuntimeException("Failed to load resources from " + resourcePath, e);
        }
    }

    private void readTagMap(Document doc, String tagName, Map<String, String> target) {
        NodeList nodes = doc.getElementsByTagName(tagName);
        for (int i = 0; i < nodes.getLength(); i++) {
            Element el = (Element) nodes.item(i);
            target.put(el.getAttribute("key"), el.getTextContent().trim());
        }
    }

    public String getUiText(String key) {
        return uiTexts.getOrDefault(key, key);
    }

    public String getQuestionText(String key) {
        return questions.getOrDefault(key, key);
    }

    public String getOptionText(String key) {
        return options.getOrDefault(key, key);
    }

    public String getVerdictText(String key) {
        return verdictTexts.getOrDefault(key, key);
    }

    public String getVerdictImagePath(String key) {
        return verdictImages.get(key);
    }
}
