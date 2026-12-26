using System.Collections.Generic;
using UnityEngine;

namespace CityTransportTycoon
{
    [System.Serializable]
    public sealed class BusRouteData
    {
        public int Id;
        public string Name;
        public List<int> StopIds = new List<int>();
        public List<Vector3> Path = new List<Vector3>();
    }

    /// <summary>Builds, draws and saves bus routes using the road graph and placed stops.</summary>
    public sealed class BusRouteManager : MonoBehaviour
    {
        [System.Serializable]
        private sealed class RouteSaveData
        {
            public List<BusRouteData> Routes = new List<BusRouteData>();
        }

        private readonly List<BusRouteData> routes = new List<BusRouteData>();
        private readonly List<int> draftStopIds = new List<int>();
        private readonly List<LineRenderer> routeRenderers = new List<LineRenderer>();
        private RoadNetwork roadNetwork;
        private BusStopManager stopManager;
        private Transform routeRoot;
        private Material routeMaterial;
        private static readonly Color[] RouteColors =
        {
            new Color(1f, 0.55f, 0.12f),
            new Color(0.15f, 0.72f, 0.95f),
            new Color(0.25f, 0.82f, 0.48f),
            new Color(0.78f, 0.42f, 0.92f),
            new Color(0.95f, 0.82f, 0.22f)
        };

        public IReadOnlyList<BusRouteData> Routes => routes;
        public IReadOnlyList<int> DraftStopIds => draftStopIds;
        public int RouteCount => routes.Count;
        public bool HasDraft => draftStopIds.Count > 0;

        public void Initialize(RoadNetwork network, BusStopManager stops)
        {
            roadNetwork = network;
            stopManager = stops;
            routeRoot = new GameObject("Bus Routes").transform;
            routeRoot.SetParent(transform, false);
            Shader shader = Shader.Find("Sprites/Default");
            routeMaterial = new Material(shader) { name = "Bus route line" };
            LoadFromPrefs();
        }

        public void ClearForNewGame()
        {
            routes.Clear();
            draftStopIds.Clear();
            if (routeRoot != null)
                for (int i = routeRoot.childCount - 1; i >= 0; i--)
                    Object.Destroy(routeRoot.GetChild(i).gameObject);
            PlayerPrefs.DeleteKey("ctt_bus_routes");
        }

        public bool AddStopToDraft(int stopId, out string message)
        {
            if (stopManager == null || FindStop(stopId) == null)
            {
                message = "Parada não encontrada.";
                return false;
            }
            if (draftStopIds.Contains(stopId))
            {
                message = "Essa parada já está na sequência.";
                return false;
            }
            draftStopIds.Add(stopId);
            message = "Parada adicionada à linha.";
            return true;
        }

        public void RemoveLastDraftStop()
        {
            if (draftStopIds.Count > 0)
                draftStopIds.RemoveAt(draftStopIds.Count - 1);
        }

        public void ClearDraft() => draftStopIds.Clear();

        public bool TryCreateRoute(string routeName, out string message)
        {
            if (draftStopIds.Count < 2)
            {
                message = "Selecione pelo menos duas paradas.";
                return false;
            }

            var route = new BusRouteData
            {
                Id = routes.Count + 1,
                Name = string.IsNullOrWhiteSpace(routeName) ? "Linha " + (routes.Count + 1) : routeName.Trim(),
                StopIds = new List<int>(draftStopIds)
            };

            if (!TryBuildRoutePath(route, out message))
                return false;

            routes.Add(route);
            CreateRouteVisual(route);
            draftStopIds.Clear();
            SaveToPrefs();
            message = route.Name + " criada com " + route.StopIds.Count + " paradas.";
            return true;
        }

        public void SaveToPrefs()
        {
            var save = new RouteSaveData { Routes = new List<BusRouteData>(routes) };
            PlayerPrefs.SetString("ctt_bus_routes", JsonUtility.ToJson(save));
            PlayerPrefs.Save();
        }

        private bool TryBuildRoutePath(BusRouteData route, out string message)
        {
            route.Path.Clear();
            for (int i = 0; i < route.StopIds.Count; i++)
            {
                BusStopData stop = FindStop(route.StopIds[i]);
                if (stop == null)
                {
                    message = "Uma das paradas da linha não existe mais.";
                    return false;
                }

                if (i == 0)
                    route.Path.Add(stop.Position + Vector3.up * 0.25f);

                if (i == route.StopIds.Count - 1)
                {
                    route.Path.Add(stop.Position + Vector3.up * 0.25f);
                    continue;
                }

                BusStopData nextStop = FindStop(route.StopIds[i + 1]);
                if (nextStop == null || !roadNetwork.TryFindPath(stop.Position, nextStop.Position, out List<Vector3> roadPath))
                {
                    message = "Não foi possível encontrar um caminho entre duas paradas.";
                    return false;
                }

                for (int p = 0; p < roadPath.Count; p++)
                {
                    Vector3 point = roadPath[p] + Vector3.up * 0.35f;
                    if (route.Path.Count == 0 || Vector3.Distance(route.Path[route.Path.Count - 1], point) > 0.5f)
                        route.Path.Add(point);
                }
                route.Path.Add(nextStop.Position + Vector3.up * 0.25f);
            }

            // Complete the circuit by returning through the same streets in reverse order.
            // This keeps vehicles moving continuously instead of teleporting to the first stop.
            int outboundPointCount = route.Path.Count;
            for (int p = outboundPointCount - 2; p > 0; p--)
                route.Path.Add(route.Path[p]);

            message = string.Empty;
            return route.Path.Count >= 3;
        }

        private void CreateRouteVisual(BusRouteData route)
        {
            var lineObject = new GameObject(route.Name + " - Trajeto");
            lineObject.transform.SetParent(routeRoot, false);
            var line = lineObject.AddComponent<LineRenderer>();
            line.useWorldSpace = true;
            line.positionCount = route.Path.Count;
            line.SetPositions(route.Path.ToArray());
            line.startWidth = 1.15f;
            line.endWidth = 1.15f;
            line.numCapVertices = 4;
            line.numCornerVertices = 2;
            line.material = routeMaterial;
            Color color = RouteColors[(route.Id - 1) % RouteColors.Length];
            line.startColor = color;
            line.endColor = color;
            routeRenderers.Add(line);
        }

        private void LoadFromPrefs()
        {
            string json = PlayerPrefs.GetString("ctt_bus_routes", "");
            if (string.IsNullOrEmpty(json)) return;
            RouteSaveData save = JsonUtility.FromJson<RouteSaveData>(json);
            if (save == null || save.Routes == null) return;

            for (int i = 0; i < save.Routes.Count; i++)
            {
                BusRouteData route = save.Routes[i];
                if (route == null || route.StopIds == null || route.StopIds.Count < 2) continue;
                if (!TryBuildRoutePath(route, out _)) continue;
                routes.Add(route);
                CreateRouteVisual(route);
            }
        }

        private BusStopData FindStop(int id)
        {
            if (stopManager == null) return null;
            IReadOnlyList<BusStopData> stops = stopManager.Stops;
            for (int i = 0; i < stops.Count; i++)
                if (stops[i].Id == id) return stops[i];
            return null;
        }
    }
}
