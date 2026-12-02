package com.box.l10n.mojito.react;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;

public class LinkConfigGitDefaultBranchNameTest {

  LinkConfig bind(Map<String, String> properties) {
    LinkConfig linkConfig = new LinkConfig();
    new Binder(new MapConfigurationPropertySource(properties))
        .bind("l10n", Bindable.ofInstance(linkConfig));
    return linkConfig;
  }

  @Test
  public void bindsGitDefaultBranchNameAndSendsItToTheFrontend() throws Exception {
    LinkConfig linkConfig =
        bind(
            Map.of(
                "l10n.link.webapp.gitDefaultBranchName", "main",
                "l10n.link.webapp.location.url",
                    "https://github.com/pinternal/webapp/blob/${gitRef}/${filePath}#L${lineNumber}",
                "l10n.link.other.location.url", "https://example.com/${filePath}"));

    assertEquals("main", linkConfig.getLink().get("webapp").getGitDefaultBranchName());
    assertNull(linkConfig.getLink().get("other").getGitDefaultBranchName());

    JsonNode json = new ObjectMapper().valueToTree(linkConfig);
    assertEquals("main", json.at("/link/webapp/gitDefaultBranchName").asText());
    assertEquals(
        "https://github.com/pinternal/webapp/blob/${gitRef}/${filePath}#L${lineNumber}",
        json.at("/link/webapp/location/url").asText());
    assertEquals(true, json.at("/link/other/gitDefaultBranchName").isNull());
  }

  @Test
  public void bindsKebabCaseProperty() {
    LinkConfig linkConfig = bind(Map.of("l10n.link.webapp.git-default-branch-name", "main"));

    assertEquals("main", linkConfig.getLink().get("webapp").getGitDefaultBranchName());
  }
}
