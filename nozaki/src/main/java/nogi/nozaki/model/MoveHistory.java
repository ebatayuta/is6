package nogi.nozaki.model;

public class MoveHistory {
  private String matchId;
  private int moveOrder;
  private String turn;
  private int moveFrom;
  private int moveTo;

  public MoveHistory() {
  }

  public MoveHistory(String matchId, int moveOrder, String turn, int moveFrom, int moveTo) {
    this.matchId = matchId;
    this.moveOrder = moveOrder;
    this.turn = turn;
    this.moveFrom = moveFrom;
    this.moveTo = moveTo;
  }

  public String getMatchId() {
    return matchId;
  }

  public void setMatchId(String matchId) {
    this.matchId = matchId;
  }

  public int getMoveOrder() {
    return moveOrder;
  }

  public void setMoveOrder(int moveOrder) {
    this.moveOrder = moveOrder;
  }

  public String getTurn() {
    return turn;
  }

  public void setTurn(String turn) {
    this.turn = turn;
  }

  public int getMoveFrom() {
    return moveFrom;
  }

  public void setMoveFrom(int moveFrom) {
    this.moveFrom = moveFrom;
  }

  public int getMoveTo() {
    return moveTo;
  }

  public void setMoveTo(int moveTo) {
    this.moveTo = moveTo;
  }
}
