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

  function renderBoard() {
    boardElement.replaceChildren();
    const board = boardElement.dataset.board;
    for (let index = 0; index < board.length; index += 1) {
      const square = document.createElement("button");
      square.type = "button";
      square.className = "square";
      square.setAttribute("role", "gridcell");
      square.setAttribute("aria-label", `盤面 ${index + 1}`);
      square.textContent = pieces[board[index]] || "";
      square.addEventListener("click", () => selectSquare(index));
      boardElement.appendChild(square);
    }
  }

  function selectSquare(index) {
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
      document.getElementById("turn").textContent = result.turn;
      document.getElementById("move-error").textContent = "";
      renderBoard();
    }).catch((error) => {
      document.getElementById("move-error").textContent = error.message;
      renderBoard();
    });
  }

  renderBoard();
})();
