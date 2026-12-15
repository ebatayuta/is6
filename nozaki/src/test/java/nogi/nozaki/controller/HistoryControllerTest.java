package nogi.nozaki.controller;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc(addFilters = false)
class HistoryControllerTest {

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private JdbcTemplate jdbcTemplate;

  @Test
  void finishedMatchHistoryShowsBoardWinnerReasonAndMoveOrder() throws Exception {
    String matchId = createMatch();
    jdbcTemplate.update("UPDATE match_info SET board = ?, turn = ?, state = ? WHERE matchId = ?",
        "final-board", "黒", "CHECKMATE_WHITE_WIN", matchId);
    jdbcTemplate.update("INSERT INTO move_history (matchId, moveOrder, turn, moveFrom, moveTo) VALUES (?, ?, ?, ?, ?)",
        matchId, 1, "白", 52, 36);
    jdbcTemplate.update("INSERT INTO move_history (matchId, moveOrder, turn, moveFrom, moveTo) VALUES (?, ?, ?, ?, ?)",
        matchId, 2, "黒", 12, 28);

    mockMvc.perform(post("/matches/history").param("matchId", matchId))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/matches/" + matchId + "/history"));

    mockMvc.perform(get("/matches/" + matchId + "/history"))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("勝者")))
        .andExpect(content().string(containsString("白")))
        .andExpect(content().string(containsString("終了理由")))
        .andExpect(content().string(containsString("チェックメイト")))
        .andExpect(content().string(containsString("移動元: <span>52</span>")))
        .andExpect(content().string(containsString("移動先: <span>36</span>")))
        .andExpect(content().string(containsString("移動元: <span>12</span>")));
  }

  @Test
  void ongoingMatchCannotBeOpenedAsHistory() throws Exception {
    String matchId = createMatch();

    mockMvc.perform(post("/matches/history").param("matchId", matchId))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/matches"));
  }

  @Test
  void unknownMatchCannotBeOpenedAsHistory() throws Exception {
    mockMvc.perform(post("/matches/history").param("matchId", "missing-match"))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/matches"));
  }

  @Test
  void stalemateMatchHistoryShowsDrawAndStalemateReason() throws Exception {
    String matchId = createMatch();
    jdbcTemplate.update("UPDATE match_info SET board = ?, turn = ?, state = ? WHERE matchId = ?",
        "stalemate-board", "黒", "STALEMATE_DRAW", matchId);
    jdbcTemplate.update("INSERT INTO move_history (matchId, moveOrder, turn, moveFrom, moveTo) VALUES (?, ?, ?, ?, ?)",
        matchId, 1, "白", 52, 36);

    mockMvc.perform(post("/matches/history").param("matchId", matchId))
        .andExpect(status().is3xxRedirection())
        .andExpect(redirectedUrl("/matches/" + matchId + "/history"));

    mockMvc.perform(get("/matches/" + matchId + "/history"))
        .andExpect(status().isOk())
        .andExpect(content().string(containsString("勝者")))
        .andExpect(content().string(containsString("引き分け")))
        .andExpect(content().string(containsString("終了理由")))
        .andExpect(content().string(containsString("ステイルメイト")))
        .andExpect(content().string(containsString("移動元: <span>52</span>")))
        .andExpect(content().string(containsString("移動先: <span>36</span>")));
  }

  private String createMatch() throws Exception {
    MvcResult result = mockMvc.perform(post("/matches/create").param("playerName", "white-player"))
        .andReturn();
    String url = result.getResponse().getRedirectedUrl();
    return url.substring("/matches/".length(), url.indexOf('?'));
  }
}
