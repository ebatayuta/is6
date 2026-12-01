(function () {
  const boardElement = document.getElementById("board");
  if (!boardElement) {
    return;
  }

  const pieces = {
    "P": "♙", "N": "♘", "B": "♗", "R": "♖", "Q": "♕", "K": "♔",
    "p": "♟", "n": "♞", "b": "♝", "r": "♜", "q": "♛", "k": "♚"
  };
  let selectedIndex = null;

  function renderStatus(result) {
    const statusElement = document.getElementById("match-status");
    if (!statusElement) {
      return;
    }
    if (result && result.status === "CHECKMATE") {
      statusElement.textContent = `チェックメイト 勝者: ${result.winner === "白" ? "白側" : "黒側"}`;
      boardElement.dataset.matchState = result.state;
    } else if (result && result.status === "CHECK") {
      statusElement.textContent = "チェック";
    } else if (boardElement.dataset.matchState && boardElement.dataset.matchState.startsWith("CHECKMATE")) {
      statusElement.textContent = `対局終了 勝者: ${boardElement.dataset.matchState.includes("WHITE_WIN") ? "白側" : "黒側"}`;
    } else {
      statusElement.textContent = "対局中";
    }
  }

  function renderBoard() {
    boardElement.replaceChildren();
    const board = boardElement.dataset.board;
    const finished = boardElement.dataset.matchState && boardElement.dataset.matchState.startsWith("CHECKMATE");
    for (let index = 0; index < board.length; index += 1) {
      const square = document.createElement("button");
      square.type = "button";
      square.className = "square";
      square.setAttribute("role", "gridcell");
      square.setAttribute("aria-label", `盤面 ${index + 1}`);
      square.textContent = pieces[board[index]] || "";
      square.disabled = finished;
      square.addEventListener("click", () => selectSquare(index));
      boardElement.appendChild(square);
    }
  }

  function selectSquare(index) {
    if (boardElement.dataset.matchState && boardElement.dataset.matchState.startsWith("CHECKMATE")) {
      return;
    }
    if (selectedIndex === null) {
      selectedIndex = index;
      boardElement.children[index].classList.add("selected");
      return;
    }

    const from = selectedIndex;
    selectedIndex = null;
    submitMove(from, index);
  }

  function submitMove(from, to) {
    const body = new URLSearchParams({
      playerName: boardElement.dataset.playerName,
      from: String(from),
      to: String(to)
    });
    fetch(`/matches/${boardElement.dataset.matchId}/move`, {
      method: "POST",
      headers: { "Content-Type": "application/x-www-form-urlencoded" },
      body
    }).then(async (response) => {
      const result = await response.json();
      if (!response.ok) {
        throw new Error(result.error);
      }
      boardElement.dataset.board = result.board;
      boardElement.dataset.matchState = result.state;
      document.getElementById("turn").textContent = result.turn;
      document.getElementById("move-error").textContent = "";
      renderStatus(result);
      renderBoard();
    }).catch((error) => {
      document.getElementById("move-error").textContent = error.message;
      renderBoard();
    });
  }

  renderStatus();
  renderBoard();
})();
