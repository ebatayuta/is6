package nogi.nozaki.model;

import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface MatchMapper {

  @Insert("INSERT INTO match_info (matchId, white, black, board, turn, state, "
      + "whiteTimeRemainingMs, blackTimeRemainingMs, clockStartedAt, clockStarted) "
      + "VALUES (#{matchId}, #{white}, #{black}, #{board}, #{turn}, #{state}, "
      + "#{whiteTimeRemainingMs}, #{blackTimeRemainingMs}, #{clockStartedAt}, #{clockStarted})")
  void insertMatch(Match match);

  @Select("SELECT matchId, white, black, board, turn, state, whiteTimeRemainingMs, "
      + "blackTimeRemainingMs, clockStartedAt, clockStarted "
      + "FROM match_info WHERE matchId = #{matchId}")
  Match selectByMatchId(String matchId);

  @Update("UPDATE match_info SET black = #{black} WHERE matchId = #{matchId}")
  void updateBlack(Match match);

  @Update("UPDATE match_info SET board = #{board}, turn = #{turn}, state = #{state}, "
      + "whiteTimeRemainingMs = #{whiteTimeRemainingMs}, "
      + "blackTimeRemainingMs = #{blackTimeRemainingMs}, "
      + "clockStartedAt = #{clockStartedAt}, clockStarted = #{clockStarted} "
      + "WHERE matchId = #{matchId}")
  void updateBoardTurnAndState(Match match);

  @Update("UPDATE match_info SET state = #{state}, "
      + "whiteTimeRemainingMs = #{whiteTimeRemainingMs}, "
      + "blackTimeRemainingMs = #{blackTimeRemainingMs}, "
      + "clockStartedAt = #{clockStartedAt}, clockStarted = #{clockStarted} "
      + "WHERE matchId = #{matchId}")
  void updateClock(Match match);

  @Insert("INSERT INTO move_history (matchId, moveOrder, turn, moveFrom, moveTo) "
      + "VALUES (#{matchId}, #{moveOrder}, #{turn}, #{moveFrom}, #{moveTo})")
  void insertMoveHistory(MoveHistory moveHistory);

  @Select("SELECT COALESCE(MAX(moveOrder), 0) FROM move_history WHERE matchId = #{matchId}")
  int selectMoveCount(String matchId);

  @Select("SELECT matchId, moveOrder, turn, moveFrom, moveTo "
      + "FROM move_history WHERE matchId = #{matchId} ORDER BY moveOrder")
  List<MoveHistory> selectMoveHistory(String matchId);
}
