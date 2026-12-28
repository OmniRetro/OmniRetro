game.watch(["health"], (values) => {
  document.getElementById("health").textContent = values.health;
});
