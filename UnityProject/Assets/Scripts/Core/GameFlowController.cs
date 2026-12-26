using System.Collections.Generic;
using System.Linq;
using UnityEngine;

namespace CityTransportTycoon
{
    public sealed class GameFlowController : MonoBehaviour
    {
        private enum Screen { MainMenu, NewGame, Playing, Paused }

        private Screen screen = Screen.MainMenu;
        private OrbitCameraController cameraController;
        private BusStopManager busStopManager;
        private BusRouteManager busRouteManager;
        private BusFleetManager busFleetManager;
        private string routeNameInput = "Linha 1";
        private string worldActionMessage = "";
        private string cityName = "Teresina";
        private string stateName = "Piauí";
        private string companyName = "Nova empresa";
        private string activePanel = "";
        private float gameMinutes = 8f * 60f;
        private float money = 250000f;
        private int gameDay = 1;
        private int speed = 1;
        private bool hasSave;

        private GUIStyle titleStyle;
        private GUIStyle subtitleStyle;
        private GUIStyle panelStyle;
        private GUIStyle buttonStyle;
        private GUIStyle primaryButtonStyle;
        private GUIStyle smallButtonStyle;
        private GUIStyle hudStyle;
        private GUIStyle labelStyle;
        private GUIStyle fieldStyle;
        private GUIStyle mutedStyle;

        public void Initialize(OrbitCameraController controller)
        {
            cameraController = controller;
            busStopManager = GetComponent<BusStopManager>();
            busRouteManager = GetComponent<BusRouteManager>();
            busFleetManager = GetComponent<BusFleetManager>();
            hasSave = PlayerPrefs.GetInt("ctt_save_exists", 0) == 1;
            if (hasSave)
            {
                cityName = PlayerPrefs.GetString("ctt_city", "Teresina");
                stateName = PlayerPrefs.GetString("ctt_state", "Piauí");
                companyName = PlayerPrefs.GetString("ctt_company", "Minha empresa");
                money = PlayerPrefs.GetFloat("ctt_money", 250000f);
                gameDay = PlayerPrefs.GetInt("ctt_day", 1);
                gameMinutes = PlayerPrefs.GetFloat("ctt_minutes", 480f);
            }
            SetCameraEnabled(false);
        }

        private void Update()
        {
            float activeSimulationSpeed = screen == Screen.Playing ? speed : 0f;
            if (busFleetManager != null)
                busFleetManager.SetSimulationSpeed(activeSimulationSpeed);
            if (busStopManager != null)
                busStopManager.SetSimulationSpeed(activeSimulationSpeed);

            if (screen == Screen.Playing && busStopManager != null && busStopManager.IsPlacementMode && Input.GetMouseButtonDown(0))
                TryPlaceBusStopFromMouse();

            if (screen == Screen.Playing && speed > 0)
            {
                gameMinutes += Time.deltaTime * speed * 2.0f;
                if (gameMinutes >= 1440f)
                {
                    gameMinutes -= 1440f;
                    gameDay++;
                    SaveGame();
                }
            }

            if (Input.GetKeyDown(KeyCode.Escape))
            {
                if (busStopManager != null && busStopManager.IsPlacementMode)
                {
                    busStopManager.CancelPlacement();
                    worldActionMessage = "Posicionamento cancelado.";
                }
                else if (screen == Screen.Playing)
                {
                    screen = Screen.Paused;
                    SetCameraEnabled(false);
                }
                else if (screen == Screen.Paused)
                {
                    screen = Screen.Playing;
                    SetCameraEnabled(true);
                    activePanel = "";
                }
                else if (screen == Screen.NewGame)
                    screen = Screen.MainMenu;
                else if (screen == Screen.MainMenu)
                    Application.Quit();
            }
        }

        private void OnGUI()
        {
            EnsureStyles();
            switch (screen)
            {
                case Screen.MainMenu: DrawMainMenu(); break;
                case Screen.NewGame: DrawNewGame(); break;
                case Screen.Playing: DrawGameHud(); break;
                case Screen.Paused: DrawGameHud(); DrawPauseMenu(); break;
            }
        }

        private void DrawMainMenu()
        {
            DrawDimmer(0.62f);
            float width = Mathf.Min(560f, UnityEngine.Screen.width - 40f);
            float height = 500f;
            GUILayout.BeginArea(new Rect(48f, Mathf.Max(28f, (UnityEngine.Screen.height - height) * 0.5f), width, height));
            GUILayout.Label("CITY TRANSPORT", subtitleStyle);
            GUILayout.Space(12f);
            GUILayout.Label("TYCOON", titleStyle);
            GUILayout.Label("Construa sua empresa. Conecte a cidade.", subtitleStyle);
            GUILayout.Space(42f);

            if (GUILayout.Button("NOVA PARTIDA", primaryButtonStyle, GUILayout.Height(56f)))
                screen = Screen.NewGame;

            GUI.enabled = hasSave;
            if (GUILayout.Button("CONTINUAR", buttonStyle, GUILayout.Height(50f)))
            {
                LoadSavedGame();
                EnterGame();
            }
            GUI.enabled = true;

            if (GUILayout.Button("SAIR", buttonStyle, GUILayout.Height(46f)))
                Application.Quit();

            GUILayout.FlexibleSpace();
            GUILayout.Label("SIMULADOR DE TRANSPORTE URBANO", mutedStyle);
            GUILayout.EndArea();
        }

        private void DrawNewGame()
        {
            DrawDimmer(0.76f);
            float width = Mathf.Min(620f, UnityEngine.Screen.width - 36f);
            float height = 510f;
            GUILayout.BeginArea(new Rect((UnityEngine.Screen.width - width) * 0.5f, (UnityEngine.Screen.height - height) * 0.5f, width, height), panelStyle);
            GUILayout.Label("NOVA PARTIDA", titleStyle);
            GUILayout.Label("Configure o início da sua empresa de transporte.", subtitleStyle);
            GUILayout.Space(24f);

            GUILayout.Label("CIDADE", labelStyle);
            cityName = GUILayout.TextField(cityName, fieldStyle, GUILayout.Height(42f));
            GUILayout.Space(10f);
            GUILayout.Label("ESTADO", labelStyle);
            stateName = GUILayout.TextField(stateName, fieldStyle, GUILayout.Height(42f));
            GUILayout.Space(10f);
            GUILayout.Label("NOME DA EMPRESA", labelStyle);
            companyName = GUILayout.TextField(companyName, fieldStyle, GUILayout.Height(42f));
            GUILayout.Label("O mapa exibido ainda é demonstrativo; a malha real da cidade será integrada na próxima etapa.", mutedStyle);
            GUILayout.Space(24f);

            GUILayout.BeginHorizontal();
            if (GUILayout.Button("VOLTAR", buttonStyle, GUILayout.Height(48f)))
                screen = Screen.MainMenu;
            if (GUILayout.Button("COMEÇAR", primaryButtonStyle, GUILayout.Height(48f)))
            {
                cityName = string.IsNullOrWhiteSpace(cityName) ? "Teresina" : cityName.Trim();
                stateName = string.IsNullOrWhiteSpace(stateName) ? "Piauí" : stateName.Trim();
                companyName = string.IsNullOrWhiteSpace(companyName) ? "Minha empresa" : companyName.Trim();
                if (busStopManager != null) busStopManager.ClearForNewGame();
                if (busRouteManager != null) busRouteManager.ClearForNewGame();
                if (busFleetManager != null) busFleetManager.ClearForNewGame();
                money = 250000f;
                gameDay = 1;
                gameMinutes = 480f;
                speed = 1;
                activePanel = "";
                SaveGame();
                EnterGame();
            }
            GUILayout.EndHorizontal();
            GUILayout.EndArea();
        }

        private void DrawGameHud()
        {
            DrawTopBar();
            DrawBottomBar();
            if (!string.IsNullOrEmpty(activePanel))
                DrawActionPanel();
        }

        private void DrawTopBar()
        {
            GUILayout.BeginArea(new Rect(16f, 14f, UnityEngine.Screen.width - 32f, 64f), hudStyle);
            GUILayout.BeginHorizontal();
            GUILayout.Label(companyName.ToUpperInvariant(), labelStyle, GUILayout.Width(230f));
            GUILayout.Label(cityName + " - " + stateName + "  |  MAPA DE TESTE", mutedStyle, GUILayout.Width(300f));
            GUILayout.FlexibleSpace();
            GUILayout.Label("DIA " + gameDay, labelStyle, GUILayout.Width(75f));
            GUILayout.Label(GetClock(), labelStyle, GUILayout.Width(76f));
            GUILayout.Label("$ " + money.ToString("N0"), labelStyle, GUILayout.Width(145f));
            GUILayout.EndHorizontal();
            GUILayout.EndArea();
        }

        private void DrawBottomBar()
        {
            float width = Mathf.Min(760f, UnityEngine.Screen.width - 32f);
            GUILayout.BeginArea(new Rect((UnityEngine.Screen.width - width) * 0.5f, UnityEngine.Screen.height - 78f, width, 62f), hudStyle);
            GUILayout.BeginHorizontal();
            DrawToolButton("VISÃO GERAL", "VISÃO GERAL");
            DrawToolButton("LINHAS", "LINHAS");
            DrawToolButton("GARAGEM", "GARAGEM");
            DrawToolButton("PARADAS", "PARADAS");
            DrawToolButton("CIDADE", "CIDADE");
            GUILayout.FlexibleSpace();
            if (GUILayout.Button(speed == 0 ? "▶" : "Ⅱ", smallButtonStyle, GUILayout.Width(42f), GUILayout.Height(40f)))
                speed = speed == 0 ? 1 : 0;
            if (GUILayout.Button("1x", speed == 1 ? primaryButtonStyle : smallButtonStyle, GUILayout.Width(46f), GUILayout.Height(40f))) speed = 1;
            if (GUILayout.Button("2x", speed == 2 ? primaryButtonStyle : smallButtonStyle, GUILayout.Width(46f), GUILayout.Height(40f))) speed = 2;
            if (GUILayout.Button("3x", speed == 3 ? primaryButtonStyle : smallButtonStyle, GUILayout.Width(46f), GUILayout.Height(40f))) speed = 3;
            GUILayout.EndHorizontal();
            GUILayout.EndArea();
        }

        private void DrawToolButton(string label, string panel)
        {
            bool selected = activePanel == panel;
            if (GUILayout.Button(label, selected ? primaryButtonStyle : smallButtonStyle, GUILayout.Height(40f)))
                activePanel = selected ? "" : panel;
        }

        private void DrawActionPanel()
        {
            float width = Mathf.Min(420f, UnityEngine.Screen.width - 32f);
            GUILayout.BeginArea(new Rect(16f, 92f, width, UnityEngine.Screen.height - 190f), panelStyle);
            GUILayout.BeginHorizontal();
            GUILayout.Label(activePanel, titleStyle);
            GUILayout.FlexibleSpace();
            if (GUILayout.Button("FECHAR", smallButtonStyle, GUILayout.Width(82f), GUILayout.Height(34f)))
                activePanel = "";
            GUILayout.EndHorizontal();
            GUILayout.Space(12f);

            switch (activePanel)
            {
                case "VISÃO GERAL":
                    GUILayout.Label("Resumo da operação", labelStyle);
                    GUILayout.Label("Empresa: " + companyName, subtitleStyle);
                    GUILayout.Label("Localização: " + cityName + " - " + stateName, subtitleStyle);
                    GUILayout.Label("Capital disponível: $ " + money.ToString("N0"), subtitleStyle);
                    GUILayout.Label("Dia de operação: " + gameDay, subtitleStyle);
                    break;
                case "LINHAS":
                    DrawRoutesPanel();
                    break;
                case "GARAGEM":
                    DrawGaragePanel();
                    break;
                case "PARADAS":
                    GUILayout.Label("Pontos de parada", labelStyle);
                    GUILayout.Label("Paradas construídas: " + (busStopManager != null ? busStopManager.StopCount : 0), subtitleStyle);
                    GUILayout.Label("Passageiros aguardando: " + (busStopManager != null ? busStopManager.TotalWaitingPassengers : 0), subtitleStyle);
                    GUILayout.Label("Cada parada comporta até 40 pessoas na fila. A barra indica a ocupação.", mutedStyle);
                    if (busStopManager != null)
                    {
                        IReadOnlyList<BusStopData> passengerStops = busStopManager.Stops;
                        for (int i = 0; i < passengerStops.Count; i++)
                            GUILayout.Label(passengerStops[i].Name + ": " + passengerStops[i].WaitingPassengers + "/40 aguardando", subtitleStyle);
                    }
                    GUILayout.Space(12f);
                    if (busStopManager != null && !busStopManager.IsPlacementMode)
                    {
                        GUI.enabled = money >= BusStopManager.ConstructionCost;
                        if (GUILayout.Button("CONSTRUIR PARADA  -  $ 1.500", primaryButtonStyle, GUILayout.Height(46f)))
                        {
                            busStopManager.BeginPlacement();
                            worldActionMessage = "Clique próximo à pista para posicionar a parada. ESC cancela.";
                        }
                        GUI.enabled = true;
                        if (money < BusStopManager.ConstructionCost)
                            GUILayout.Label("Saldo insuficiente para construir uma parada.", mutedStyle);
                    }
                    else if (busStopManager != null && busStopManager.IsPlacementMode)
                    {
                        GUILayout.Label("MODO DE POSICIONAMENTO ATIVO", labelStyle);
                        GUILayout.Label("Clique junto à rua para construir. Pressione ESC para cancelar.", subtitleStyle);
                        if (GUILayout.Button("CANCELAR", buttonStyle, GUILayout.Height(40f)))
                            busStopManager.CancelPlacement();
                    }
                    if (!string.IsNullOrEmpty(worldActionMessage))
                    {
                        GUILayout.Space(10f);
                        GUILayout.Label(worldActionMessage, subtitleStyle);
                    }
                    break;
                case "CIDADE":
                    GUILayout.Label("Cidade: " + cityName, labelStyle);
                    GUILayout.Label("O mapa real e a geração urbana por regiões serão integrados nesta área do projeto.", subtitleStyle);
                    break;
            }
            GUILayout.EndArea();
        }

        private void DrawPauseMenu()
        {
            DrawDimmer(0.68f);
            float width = Mathf.Min(460f, UnityEngine.Screen.width - 36f);
            GUILayout.BeginArea(new Rect((UnityEngine.Screen.width - width) * 0.5f, (UnityEngine.Screen.height - 330f) * 0.5f, width, 330f), panelStyle);
            GUILayout.Label("JOGO PAUSADO", titleStyle);
            GUILayout.Space(24f);
            if (GUILayout.Button("CONTINUAR", primaryButtonStyle, GUILayout.Height(48f)))
            {
                screen = Screen.Playing;
                SetCameraEnabled(true);
            }
            if (GUILayout.Button("SALVAR PARTIDA", buttonStyle, GUILayout.Height(46f)))
                SaveGame();
            if (GUILayout.Button("MENU PRINCIPAL", buttonStyle, GUILayout.Height(46f)))
            {
                SaveGame();
                screen = Screen.MainMenu;
                SetCameraEnabled(false);
            }
            GUILayout.EndArea();
        }




        private void DrawGaragePanel()
        {
            if (busFleetManager == null || busRouteManager == null)
            {
                GUILayout.Label("Sistema de garagem indisponível.", mutedStyle);
                return;
            }

            GUILayout.Label("Frota: " + busFleetManager.VehicleCount + " veículos", labelStyle);
            GUILayout.Label("Garagem inicial", subtitleStyle);
            GUILayout.Space(8f);
            GUILayout.Label("MICRO-ÔNIBUS URBANO", labelStyle);
            GUILayout.Label("Capacidade: 25 passageiros  |  Velocidade: 36 km/h", subtitleStyle);
            GUILayout.Label("Preço de compra: $ " + BusFleetManager.StarterBusPrice.ToString("N0"), subtitleStyle);

            GUI.enabled = money >= BusFleetManager.StarterBusPrice;
            if (GUILayout.Button("COMPRAR ÔNIBUS", primaryButtonStyle, GUILayout.Height(44f)))
            {
                if (busFleetManager.TryPurchaseStarterBus(out worldActionMessage))
                {
                    money -= BusFleetManager.StarterBusPrice;
                    SaveGame();
                }
            }
            GUI.enabled = true;
            if (money < BusFleetManager.StarterBusPrice)
                GUILayout.Label("Saldo insuficiente para comprar este veículo.", mutedStyle);

            GUILayout.Space(14f);
            GUILayout.Label("Veículos da frota", labelStyle);
            IReadOnlyList<BusVehicleData> vehicles = busFleetManager.Vehicles;
            IReadOnlyList<BusRouteData> routes = busRouteManager.Routes;
            if (vehicles.Count == 0)
                GUILayout.Label("Sua garagem ainda está vazia.", subtitleStyle);

            for (int i = 0; i < vehicles.Count; i++)
            {
                BusVehicleData vehicle = vehicles[i];
                GUILayout.Space(8f);
                GUILayout.Label(vehicle.Name + " — " + vehicle.Model, labelStyle);
                GUILayout.Label("Ocupação: " + vehicle.PassengersOnboard + "/" + vehicle.Capacity + " passageiros", subtitleStyle);

                string assignedName = "Sem linha atribuída";
                for (int r = 0; r < routes.Count; r++)
                    if (routes[r].Id == vehicle.AssignedRouteId) assignedName = routes[r].Name;
                GUILayout.Label("Linha: " + assignedName, subtitleStyle);

                if (routes.Count == 0)
                {
                    GUILayout.Label("Crie uma linha antes de atribuir este ônibus.", mutedStyle);
                }
                else
                {
                    GUILayout.BeginHorizontal();
                    for (int r = 0; r < routes.Count; r++)
                    {
                        BusRouteData route = routes[r];
                        bool isAssigned = vehicle.AssignedRouteId == route.Id;
                        if (GUILayout.Button(isAssigned ? route.Name + " ✓" : "ATRIBUIR " + route.Name,
                                isAssigned ? primaryButtonStyle : smallButtonStyle, GUILayout.Height(34f)))
                        {
                            busFleetManager.AssignToRoute(vehicle.Id, route.Id, out worldActionMessage);
                            SaveGame();
                        }
                    }
                    GUILayout.EndHorizontal();
                }
            }

            if (!string.IsNullOrEmpty(worldActionMessage))
            {
                GUILayout.Space(8f);
                GUILayout.Label(worldActionMessage, mutedStyle);
            }
        }

        private void DrawRoutesPanel()
        {
            GUILayout.Label("Gerenciamento de linhas", labelStyle);
            GUILayout.Label("Linhas criadas: " + (busRouteManager != null ? busRouteManager.RouteCount : 0), subtitleStyle);
            GUILayout.Space(10f);

            if (busRouteManager == null || busStopManager == null)
            {
                GUILayout.Label("Sistema de linhas indisponível.", mutedStyle);
                return;
            }

            GUILayout.Label("1. Escolha as paradas na ordem do percurso", labelStyle);
            IReadOnlyList<BusStopData> stops = busStopManager.Stops;
            if (stops.Count == 0)
            {
                GUILayout.Label("Construa pelo menos duas paradas antes de criar uma linha.", subtitleStyle);
            }
            else
            {
                for (int i = 0; i < stops.Count; i++)
                {
                    BusStopData stop = stops[i];
                    bool selected = busRouteManager.DraftStopIds.Contains(stop.Id);
                    GUILayout.BeginHorizontal();
                    GUILayout.Label(stop.Name, subtitleStyle, GUILayout.Width(180f));
                    GUILayout.FlexibleSpace();
                    GUI.enabled = !selected;
                    if (GUILayout.Button(selected ? "ADICIONADA" : "ADICIONAR", selected ? smallButtonStyle : buttonStyle,
                            GUILayout.Width(112f), GUILayout.Height(32f)))
                    {
                        busRouteManager.AddStopToDraft(stop.Id, out worldActionMessage);
                    }
                    GUI.enabled = true;
                    GUILayout.EndHorizontal();
                }
            }

            GUILayout.Space(8f);
            GUILayout.Label("2. Sequência da linha (" + busRouteManager.DraftStopIds.Count + " paradas)", labelStyle);
            IReadOnlyList<int> draft = busRouteManager.DraftStopIds;
            for (int i = 0; i < draft.Count; i++)
            {
                BusStopData stop = null;
                for (int s = 0; s < stops.Count; s++)
                    if (stops[s].Id == draft[i]) { stop = stops[s]; break; }
                GUILayout.Label((i + 1) + ". " + (stop != null ? stop.Name : "Parada removida"), subtitleStyle);
            }

            GUILayout.BeginHorizontal();
            if (GUILayout.Button("REMOVER ÚLTIMA", buttonStyle, GUILayout.Height(34f)))
                busRouteManager.RemoveLastDraftStop();
            if (GUILayout.Button("LIMPAR", buttonStyle, GUILayout.Height(34f)))
                busRouteManager.ClearDraft();
            GUILayout.EndHorizontal();

            GUILayout.Space(8f);
            GUILayout.Label("3. Nome da linha", labelStyle);
            routeNameInput = GUILayout.TextField(routeNameInput, fieldStyle, GUILayout.Height(38f));
            GUI.enabled = draft.Count >= 2;
            if (GUILayout.Button("CRIAR LINHA", primaryButtonStyle, GUILayout.Height(44f)))
            {
                if (busRouteManager.TryCreateRoute(routeNameInput, out worldActionMessage))
                    routeNameInput = "Linha " + (busRouteManager.RouteCount + 1);
            }
            GUI.enabled = true;

            GUILayout.Space(12f);
            GUILayout.Label("Linhas em operação cadastradas", labelStyle);
            IReadOnlyList<BusRouteData> routes = busRouteManager.Routes;
            for (int i = 0; i < routes.Count; i++)
                GUILayout.Label(routes[i].Name + "  •  " + routes[i].StopIds.Count + " paradas", subtitleStyle);

            if (!string.IsNullOrEmpty(worldActionMessage))
            {
                GUILayout.Space(8f);
                GUILayout.Label(worldActionMessage, mutedStyle);
            }
        }

        private void TryPlaceBusStopFromMouse()
        {
            Vector3 mouse = Input.mousePosition;
            float guiY = UnityEngine.Screen.height - mouse.y;

            // Ignore only the actual HUD and panel rectangles, not the whole left side of the map.
            if (guiY < 86f || guiY > UnityEngine.Screen.height - 86f)
                return;

            if (!string.IsNullOrEmpty(activePanel))
            {
                float panelWidth = Mathf.Min(420f, UnityEngine.Screen.width - 32f);
                Rect panelRect = new Rect(16f, 92f, panelWidth, UnityEngine.Screen.height - 190f);
                if (panelRect.Contains(new Vector2(mouse.x, guiY)))
                    return;
            }

            Camera camera = Camera.main;
            if (camera == null)
            {
                worldActionMessage = "Câmera do mapa não encontrada.";
                return;
            }

            Ray ray = camera.ScreenPointToRay(mouse);
            // Road graph nodes are positioned at y=0.12, matching the road surface.
            Plane roadPlane = new Plane(Vector3.up, new Vector3(0f, 0.12f, 0f));
            if (!roadPlane.Raycast(ray, out float enter))
            {
                worldActionMessage = "Não foi possível projetar o clique no mapa. Tente outra posição da câmera.";
                return;
            }

            Vector3 worldPosition = ray.GetPoint(enter);
            if (busStopManager.TryPlaceAt(worldPosition, out string message))
            {
                money -= BusStopManager.ConstructionCost;
                SaveGame();
            }
            worldActionMessage = message;
        }

        private void EnterGame()
        {
            screen = Screen.Playing;
            SetCameraEnabled(true);
        }

        private void SetCameraEnabled(bool enabled)
        {
            if (cameraController != null) cameraController.enabled = enabled;
        }

        private void SaveGame()
        {
            if (busStopManager != null)
                busStopManager.SaveToPrefs();
            if (busRouteManager != null)
                busRouteManager.SaveToPrefs();
            if (busFleetManager != null)
                busFleetManager.SaveToPrefs();
            PlayerPrefs.SetInt("ctt_save_exists", 1);
            PlayerPrefs.SetString("ctt_city", cityName);
            PlayerPrefs.SetString("ctt_state", stateName);
            PlayerPrefs.SetString("ctt_company", companyName);
            PlayerPrefs.SetFloat("ctt_money", money);
            PlayerPrefs.SetInt("ctt_day", gameDay);
            PlayerPrefs.SetFloat("ctt_minutes", gameMinutes);
            PlayerPrefs.Save();
            hasSave = true;
        }

        private void LoadSavedGame()
        {
            cityName = PlayerPrefs.GetString("ctt_city", "Teresina");
            stateName = PlayerPrefs.GetString("ctt_state", "Piauí");
            companyName = PlayerPrefs.GetString("ctt_company", "Minha empresa");
            money = PlayerPrefs.GetFloat("ctt_money", 250000f);
            gameDay = PlayerPrefs.GetInt("ctt_day", 1);
            gameMinutes = PlayerPrefs.GetFloat("ctt_minutes", 480f);
        }

        private string GetClock()
        {
            int total = Mathf.FloorToInt(gameMinutes) % 1440;
            return (total / 60).ToString("00") + ":" + (total % 60).ToString("00");
        }

        private void DrawDimmer(float alpha)
        {
            Color previous = GUI.color;
            GUI.color = new Color(0f, 0f, 0f, alpha);
            GUI.DrawTexture(new Rect(0f, 0f, UnityEngine.Screen.width, UnityEngine.Screen.height), Texture2D.whiteTexture);
            GUI.color = previous;
        }

        private void EnsureStyles()
        {
            if (titleStyle != null) return;
            titleStyle = new GUIStyle(GUI.skin.label) { fontSize = 34, fontStyle = FontStyle.Bold, normal = { textColor = Color.white }, wordWrap = true };
            subtitleStyle = new GUIStyle(GUI.skin.label) { fontSize = 15, normal = { textColor = new Color(0.76f, 0.81f, 0.82f) }, wordWrap = true };
            panelStyle = new GUIStyle(GUI.skin.box) { padding = new RectOffset(26, 26, 24, 24), normal = { background = MakeTexture(new Color(0.055f, 0.085f, 0.10f, 0.97f)) } };
            buttonStyle = new GUIStyle(GUI.skin.button) { fontSize = 14, fontStyle = FontStyle.Bold, alignment = TextAnchor.MiddleLeft, padding = new RectOffset(18, 12, 8, 8), normal = { textColor = Color.white, background = MakeTexture(new Color(0.12f, 0.18f, 0.20f)) }, hover = { textColor = Color.white, background = MakeTexture(new Color(0.19f, 0.27f, 0.29f)) } };
            primaryButtonStyle = new GUIStyle(buttonStyle) { alignment = TextAnchor.MiddleCenter, normal = { textColor = new Color(0.08f, 0.10f, 0.10f), background = MakeTexture(new Color(0.91f, 0.62f, 0.27f)) }, hover = { textColor = Color.black, background = MakeTexture(new Color(1f, 0.72f, 0.36f)) } };
            smallButtonStyle = new GUIStyle(buttonStyle) { fontSize = 11, alignment = TextAnchor.MiddleCenter, padding = new RectOffset(7, 7, 5, 5) };
            hudStyle = new GUIStyle(GUI.skin.box) { padding = new RectOffset(16, 16, 10, 10), normal = { background = MakeTexture(new Color(0.045f, 0.07f, 0.08f, 0.94f)) } };
            labelStyle = new GUIStyle(GUI.skin.label) { fontSize = 13, fontStyle = FontStyle.Bold, normal = { textColor = Color.white }, wordWrap = true };
            fieldStyle = new GUIStyle(GUI.skin.textField) { fontSize = 16, padding = new RectOffset(12, 12, 9, 9), normal = { textColor = Color.white, background = MakeTexture(new Color(0.12f, 0.17f, 0.18f)) } };
            mutedStyle = new GUIStyle(GUI.skin.label) { fontSize = 11, normal = { textColor = new Color(0.62f, 0.70f, 0.70f) } };
        }

        private static Texture2D MakeTexture(Color color)
        {
            var texture = new Texture2D(1, 1);
            texture.SetPixel(0, 0, color);
            texture.Apply();
            return texture;
        }
    }
}
