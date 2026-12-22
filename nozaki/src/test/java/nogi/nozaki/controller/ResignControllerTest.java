package nogi.nozaki.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import nogi.nozaki.service.MatchService;

@SpringBootTest
@AutoConfigureMockMvc(addFilters = false)
class ResignControllerTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private MatchService matchService;
  @Autowired private JdbcTemplate jdbcTemplate;

  @Test
  void whiteResignsAndBlackWins() throws Exception {
    String id = createMatch("white");
    matchService.joinMatch(id, "black");

    mockMvc.perform(post("/matches/" + id + "/resign").param("playerName", "white"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("RESIGN"))
        .andExpect(jsonPath("$.winner").value("黒"))
        .andExpect(jsonPath("$.state").value("RESIGN_BLACK_WIN"));
  }

  @Test
  void blackResignsAndWhiteWins() throws Exception {
    String id = createMatch("white");
    matchService.joinMatch(id, "black");

    mockMvc.perform(post("/matches/" + id + "/resign").param("playerName", "black"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.winner").value("白"))
        .andExpect(jsonPath("$.state").value("RESIGN_WHITE_WIN"));
  }

  @Test
  void missingOpponentRejectsResignation() throws Exception {
    String id = createMatch("white");

    mockMvc.perform(post("/matches/" + id + "/resign").param("playerName", "white"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error").value("対局相手が参加していません。"));
  }

  @Test
  void unknownPlayerRejectsResignation() throws Exception {
    String id = createMatch("white");
    matchService.joinMatch(id, "black");

    mockMvc.perform(post("/matches/" + id + "/resign").param("playerName", "unknown"))
        .andExpect(status().isForbidden());
  }

  @Test
  void finishedMatchRejectsResignationWithoutChangingState() throws Exception {
    String id = createMatch("white");
    matchService.joinMatch(id, "black");
    jdbcTemplate.update("UPDATE match_info SET state = ? WHERE matchId = ?",
        "CHECKMATE_WHITE_WIN", id);

    mockMvc.perform(post("/matches/" + id + "/resign").param("playerName", "white"))
        .andExpect(status().isConflict());
  }

  private String createMatch(String playerName) throws Exception {
    MvcResult result = mockMvc.perform(post("/matches/create").param("playerName", playerName)).andReturn();
    String url = result.getResponse().getRedirectedUrl();
    return url.substring("/matches/".length(), url.indexOf('?'));
  }
}
