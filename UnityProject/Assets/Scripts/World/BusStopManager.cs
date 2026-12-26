using System.Collections.Generic;
using UnityEngine;

namespace CityTransportTycoon
{
    [System.Serializable]
    public sealed class BusStopData
    {
        public int Id;
        public string Name;
        public int RoadSegmentId;
        public Vector3 Position;
        public int WaitingPassengers;
    }

    /// <summary>Creates and manages bus stops attached to the road graph.</summary>
    public sealed class BusStopManager : MonoBehaviour
    {
        public const float ConstructionCost = 1500f;
        private readonly List<BusStopData> stops = new List<BusStopData>();
        private RoadNetwork roadNetwork;
        private Transform stopRoot;
        private Material postMaterial;
        private Material signMaterial;
        private Material occupancyBackgroundMaterial;
        private Material occupancyFillMaterial;
        private readonly Dictionary<int, Transform> occupancyBars = new Dictionary<int, Transform>();
        private readonly Dictionary<int, Material> occupancyBarMaterials = new Dictionary<int, Material>();
        private float demandAccumulator;
        private float simulationSpeed = 1f;

        public int TotalWaitingPassengers
        {
            get
            {
                int total = 0;
                for (int i = 0; i < stops.Count; i++) total += stops[i].WaitingPassengers;
                return total;
            }
        }

        public void SetSimulationSpeed(float multiplier) => simulationSpeed = Mathf.Max(0f, multiplier);

        [System.Serializable]
        private sealed class StopSaveData
        {
            public List<BusStopData> Items = new List<BusStopData>();
        }

        public int StopCount => stops.Count;
        public IReadOnlyList<BusStopData> Stops => stops;
        public bool IsPlacementMode { get; private set; }

        public void Initialize(RoadNetwork network)
        {
            roadNetwork = network;
            var root = new GameObject("Bus Stops");
            root.transform.SetParent(transform, false);
            stopRoot = root.transform;
            postMaterial = CreateMaterial("Bus stop pole", new Color(0.18f, 0.20f, 0.20f));
            signMaterial = CreateMaterial("Bus stop blue sign", new Color(0.035f, 0.28f, 0.72f));
            occupancyBackgroundMaterial = CreateMaterial("Passenger bar background", new Color(0.12f, 0.14f, 0.15f));
            occupancyFillMaterial = CreateMaterial("Passenger bar fill", new Color(0.18f, 0.78f, 0.34f));
            LoadFromPrefs();
        }

        private void Update()
        {
            float delta = Time.deltaTime * simulationSpeed;
            if (delta <= 0f || stops.Count == 0) return;

            demandAccumulator += delta;
            while (demandAccumulator >= 1f)
            {
                demandAccumulator -= 1f;
                for (int i = 0; i < stops.Count; i++)
                {
                    BusStopData stop = stops[i];
                    if (stop.WaitingPassengers >= 40) continue;
                    // Average demand: one new passenger per stop about every five real seconds at 1x (about ten in-game minutes).
                    if (Random.value < 0.20f)
                        stop.WaitingPassengers++;
                    UpdateOccupancyBar(stop);
                }
            }
        }

        public bool ProcessBusArrival(BusVehicleData vehicle, IReadOnlyList<int> routeStopIds,
            int stopId, out int boarded, out int alighted)
        {
            boarded = 0;
            alighted = 0;
            BusStopData stop = FindStop(stopId);
            if (stop == null || vehicle == null || routeStopIds == null || routeStopIds.Count < 2)
                return false;

            if (vehicle.PassengerDestinations == null)
                vehicle.PassengerDestinations = new List<int>();

            for (int i = vehicle.PassengerDestinations.Count - 1; i >= 0; i--)
            {
                if (vehicle.PassengerDestinations[i] == stopId)
                {
                    vehicle.PassengerDestinations.RemoveAt(i);
                    alighted++;
                }
            }

            int freeSeats = Mathf.Max(0, vehicle.Capacity - vehicle.PassengerDestinations.Count);
            int attempts = Mathf.Min(freeSeats, stop.WaitingPassengers);
            for (int i = 0; i < attempts; i++)
            {
                int destination = ChooseDestination(routeStopIds, stopId);
                if (destination == 0) break;
                vehicle.PassengerDestinations.Add(destination);
                stop.WaitingPassengers--;
                boarded++;
            }

            UpdateOccupancyBar(stop);
            return boarded > 0 || alighted > 0;
        }

        public void ClearForNewGame()
        {
            IsPlacementMode = false;
            stops.Clear();
            occupancyBars.Clear();
            occupancyBarMaterials.Clear();
            demandAccumulator = 0f;
            if (stopRoot != null)
                for (int i = stopRoot.childCount - 1; i >= 0; i--)
                    Object.Destroy(stopRoot.GetChild(i).gameObject);
            PlayerPrefs.DeleteKey("ctt_bus_stops");
        }

        public void BeginPlacement() => IsPlacementMode = true;
        public void CancelPlacement() => IsPlacementMode = false;

        public bool TryPlaceAt(Vector3 clickedPosition, out string message)
        {
            message = string.Empty;
            if (roadNetwork == null)
            {
                message = "Malha viária indisponível.";
                return false;
            }

            if (!roadNetwork.TryGetNearestRoadPoint(clickedPosition, out RoadSegment segment,
                    out Vector3 roadPoint, out Vector3 side, out float distance))
            {
                message = "Não foi possível encontrar uma rua.";
                return false;
            }

            // Accept clicks across the street frontage and the interior edge of a block.
            // The stop is snapped to the nearest road, so the player does not need pixel-perfect placement.
            float placementRadius = Mathf.Max(segment.Width * 0.5f + 3.5f, 21f);
            if (distance > placementRadius)
            {
                message = "Clique mais perto da rua. A parada será encaixada automaticamente na calçada.";
                return false;
            }

            Vector3 direction = roadNetwork.TryGetNode(segment.EndNodeId, out RoadNode endNode)
                ? (endNode.Position - roadPoint).normalized
                : Vector3.forward;
            direction.y = 0f;
            if (direction.sqrMagnitude < 0.01f) direction = Vector3.forward;

            // Alternate sides according to which side of the road the player clicked.
            Vector3 fromRoadToClick = clickedPosition - roadPoint;
            fromRoadToClick.y = 0f;
            if (Vector3.Dot(fromRoadToClick, side) < 0f) side = -side;

            Vector3 stopPosition = roadPoint + side * (segment.Width * 0.5f + 2.7f);
            stopPosition.y = 0.15f;

            for (int i = 0; i < stops.Count; i++)
            {
                if (Vector3.Distance(stops[i].Position, stopPosition) < 8f)
                {
                    message = "Já existe uma parada muito próxima.";
                    return false;
                }
            }

            var data = new BusStopData
            {
                Id = stops.Count + 1,
                Name = "Parada " + (stops.Count + 1),
                RoadSegmentId = segment.Id,
                Position = stopPosition
            };
            stops.Add(data);
            CreateStopVisual(data, direction, side);
            IsPlacementMode = false;
            message = data.Name + " construída.";
            return true;
        }


        public void SaveToPrefs()
        {
            var save = new StopSaveData { Items = new List<BusStopData>(stops) };
            PlayerPrefs.SetString("ctt_bus_stops", JsonUtility.ToJson(save));
            PlayerPrefs.Save();
        }

        private void LoadFromPrefs()
        {
            string json = PlayerPrefs.GetString("ctt_bus_stops", "");
            if (string.IsNullOrEmpty(json)) return;

            StopSaveData save = JsonUtility.FromJson<StopSaveData>(json);
            if (save == null || save.Items == null) return;

            for (int i = 0; i < save.Items.Count; i++)
            {
                BusStopData data = save.Items[i];
                if (data == null || roadNetwork == null) continue;
                if (!roadNetwork.TryGetNearestRoadPoint(data.Position, out RoadSegment segment,
                        out Vector3 roadPoint, out Vector3 side, out float distance))
                    continue;

                Vector3 fromRoad = data.Position - roadPoint;
                fromRoad.y = 0f;
                if (Vector3.Dot(fromRoad, side) < 0f) side = -side;
                if (!roadNetwork.TryGetNode(segment.EndNodeId, out RoadNode endNode)) continue;
                Vector3 direction = (endNode.Position - roadPoint).normalized;
                stops.Add(data);
                CreateStopVisual(data, direction, side);
            }
        }

        private void CreateStopVisual(BusStopData data, Vector3 direction, Vector3 side)
        {
            var root = new GameObject(data.Name);
            root.transform.SetParent(stopRoot, false);
            root.transform.position = data.Position;

            var pole = GameObject.CreatePrimitive(PrimitiveType.Cylinder);
            pole.name = "Pole";
            pole.transform.SetParent(root.transform, false);
            pole.transform.localPosition = new Vector3(0f, 1.35f, 0f);
            pole.transform.localScale = new Vector3(0.12f, 1.35f, 0.12f);
            pole.GetComponent<Renderer>().sharedMaterial = postMaterial;
            Object.Destroy(pole.GetComponent<Collider>());

            var board = GameObject.CreatePrimitive(PrimitiveType.Cube);
            board.name = "Blue P sign";
            board.transform.SetParent(root.transform, false);
            board.transform.localPosition = new Vector3(0f, 2.55f, 0f);
            board.transform.localScale = new Vector3(0.95f, 1.05f, 0.16f);
            board.transform.rotation = Quaternion.LookRotation(-side, Vector3.up);
            board.GetComponent<Renderer>().sharedMaterial = signMaterial;
            Object.Destroy(board.GetComponent<Collider>());

            var letterObject = new GameObject("P");
            letterObject.transform.SetParent(root.transform, false);
            letterObject.transform.position = board.transform.position + board.transform.forward * 0.095f;
            letterObject.transform.rotation = board.transform.rotation;
            var letter = letterObject.AddComponent<TextMesh>();
            letter.text = "P";
            letter.anchor = TextAnchor.MiddleCenter;
            letter.alignment = TextAlignment.Center;
            letter.fontSize = 72;
            letter.characterSize = 0.055f;
            letter.color = Color.white;
            letter.font = Resources.GetBuiltinResource<Font>("LegacyRuntime.ttf");

            var labelObject = new GameObject("Stop name");
            labelObject.transform.SetParent(root.transform, false);
            labelObject.transform.position = data.Position + Vector3.up * 3.35f;
            labelObject.transform.rotation = Quaternion.LookRotation(Vector3.up, -direction);
            var label = labelObject.AddComponent<TextMesh>();
            label.text = data.Name;
            label.anchor = TextAnchor.LowerCenter;
            label.alignment = TextAlignment.Center;
            label.fontSize = 36;
            label.characterSize = 0.035f;
            label.color = Color.white;
            label.font = Resources.GetBuiltinResource<Font>("LegacyRuntime.ttf");

            var barRoot = new GameObject("Passenger queue bar");
            barRoot.transform.SetParent(root.transform, false);
            barRoot.transform.localPosition = new Vector3(0f, 0.12f, 0f);
            barRoot.transform.localRotation = Quaternion.identity;

            GameObject background = GameObject.CreatePrimitive(PrimitiveType.Cube);
            background.name = "Bar background";
            background.transform.SetParent(barRoot.transform, false);
            background.transform.localPosition = new Vector3(0f, 0.08f, 0f);
            background.transform.localScale = new Vector3(1.8f, 0.08f, 0.18f);
            background.GetComponent<Renderer>().sharedMaterial = occupancyBackgroundMaterial;
            Object.Destroy(background.GetComponent<Collider>());

            GameObject fill = GameObject.CreatePrimitive(PrimitiveType.Cube);
            fill.name = "Bar fill";
            fill.transform.SetParent(barRoot.transform, false);
            fill.transform.localPosition = new Vector3(-0.88f, 0.13f, -0.005f);
            fill.transform.localScale = new Vector3(0.01f, 0.09f, 0.16f);
            Material individualFillMaterial = new Material(occupancyFillMaterial);
            fill.GetComponent<Renderer>().sharedMaterial = individualFillMaterial;
            Object.Destroy(fill.GetComponent<Collider>());
            occupancyBars[data.Id] = fill.transform;
            occupancyBarMaterials[data.Id] = individualFillMaterial;
            UpdateOccupancyBar(data);
        }

        private void UpdateOccupancyBar(BusStopData stop)
        {
            if (stop == null || !occupancyBars.TryGetValue(stop.Id, out Transform fill)) return;
            float ratio = Mathf.Clamp01(stop.WaitingPassengers / 40f);
            fill.localScale = new Vector3(Mathf.Max(0.01f, 1.76f * ratio), 0.09f, 0.16f);
            fill.localPosition = new Vector3(-0.88f + fill.localScale.x * 0.5f, 0.13f, -0.005f);
            if (occupancyBarMaterials.TryGetValue(stop.Id, out Material barMaterial))
                barMaterial.color = Color.Lerp(new Color(0.18f, 0.78f, 0.34f), new Color(0.9f, 0.18f, 0.12f), ratio);
        }

        private BusStopData FindStop(int id)
        {
            for (int i = 0; i < stops.Count; i++)
                if (stops[i].Id == id) return stops[i];
            return null;
        }

        private static int ChooseDestination(IReadOnlyList<int> routeStopIds, int currentStopId)
        {
            int count = 0;
            for (int i = 0; i < routeStopIds.Count; i++)
                if (routeStopIds[i] != currentStopId) count++;
            if (count == 0) return 0;
            int choice = Random.Range(0, count);
            for (int i = 0; i < routeStopIds.Count; i++)
            {
                if (routeStopIds[i] == currentStopId) continue;
                if (choice-- == 0) return routeStopIds[i];
            }
            return 0;
        }

        private static Material CreateMaterial(string name, Color color)
        {
            Shader shader = Shader.Find("Standard");
            if (shader == null) shader = Shader.Find("Universal Render Pipeline/Lit");
            return new Material(shader) { name = name, color = color };
        }
    }
}
