using System.Collections.Generic;
using UnityEngine;

namespace CityTransportTycoon
{
    [System.Serializable]
    public sealed class BusVehicleData
    {
        public int Id;
        public string Name;
        public string Model;
        public int Capacity;
        public float PurchasePrice;
        public int AssignedRouteId;
        public float Speed = 10f;
        public float PathDistance;
        public List<int> PassengerDestinations = new List<int>();
        public int LastServicedStopId;
        public int PassengersOnboard => PassengerDestinations != null ? PassengerDestinations.Count : 0;
    }

    /// <summary>Owns the purchased fleet and moves assigned buses along their route paths.</summary>
    public sealed class BusFleetManager : MonoBehaviour
    {
        public const float StarterBusPrice = 85000f;
        [System.Serializable]
        private sealed class FleetSaveData
        {
            public List<BusVehicleData> Vehicles = new List<BusVehicleData>();
        }

        private readonly List<BusVehicleData> vehicles = new List<BusVehicleData>();
        private readonly Dictionary<int, Transform> busVisuals = new Dictionary<int, Transform>();
        private BusRouteManager routeManager;
        private BusStopManager stopManager;
        private Transform fleetRoot;
        private Material bodyMaterial;
        private Material windowMaterial;
        private Material wheelMaterial;
        private float simulationSpeed = 1f;

        public IReadOnlyList<BusVehicleData> Vehicles => vehicles;
        public int VehicleCount => vehicles.Count;
        public void SetSimulationSpeed(float multiplier) => simulationSpeed = Mathf.Max(0f, multiplier);

        public void Initialize(BusRouteManager routes, BusStopManager stops)
        {
            routeManager = routes;
            stopManager = stops;
            fleetRoot = new GameObject("Bus Fleet").transform;
            fleetRoot.SetParent(transform, false);
            bodyMaterial = CreateMaterial("Bus paint - amber", new Color(0.92f, 0.48f, 0.12f));
            windowMaterial = CreateMaterial("Bus glass", new Color(0.10f, 0.20f, 0.25f));
            wheelMaterial = CreateMaterial("Bus tires", new Color(0.035f, 0.04f, 0.045f));
            LoadFromPrefs();
        }

        private void Update()
        {
            float delta = Time.deltaTime * simulationSpeed;
            if (delta <= 0f) return;
            for (int i = 0; i < vehicles.Count; i++)
            {
                BusVehicleData vehicle = vehicles[i];
                BusRouteData route = FindRoute(vehicle.AssignedRouteId);
                if (route == null || route.Path == null || route.Path.Count < 2) continue;
                float length = GetPathLength(route.Path);
                if (length <= 0.1f) continue;

                vehicle.PathDistance = (vehicle.PathDistance + vehicle.Speed * delta) % length;
                UpdateBusTransform(vehicle, route.Path, vehicle.PathDistance);
                ProcessNearbyStops(vehicle, route);
            }
        }

        public void ClearForNewGame()
        {
            vehicles.Clear();
            busVisuals.Clear();
            if (fleetRoot != null)
                for (int i = fleetRoot.childCount - 1; i >= 0; i--)
                    Object.Destroy(fleetRoot.GetChild(i).gameObject);
            PlayerPrefs.DeleteKey("ctt_bus_fleet");
        }

        public bool TryPurchaseStarterBus(out string message)
        {
            var vehicle = new BusVehicleData
            {
                Id = vehicles.Count + 1,
                Name = "Ônibus " + (vehicles.Count + 1),
                Model = "Micro-ônibus urbano",
                Capacity = 25,
                PurchasePrice = StarterBusPrice,
                Speed = 10f,
                AssignedRouteId = 0
            };
            vehicles.Add(vehicle);
            CreateBusVisual(vehicle);
            SaveToPrefs();
            message = vehicle.Name + " comprado. Capacidade: " + vehicle.Capacity + " passageiros.";
            return true;
        }

        public bool AssignToRoute(int vehicleId, int routeId, out string message)
        {
            BusVehicleData vehicle = FindVehicle(vehicleId);
            BusRouteData route = FindRoute(routeId);
            if (vehicle == null || route == null)
            {
                message = "Ônibus ou linha não encontrado.";
                return false;
            }
            vehicle.AssignedRouteId = routeId;
            vehicle.PathDistance = 0f;
            vehicle.LastServicedStopId = 0;
            SaveToPrefs();
            message = vehicle.Name + " atribuído à " + route.Name + ".";
            return true;
        }

        public void SaveToPrefs()
        {
            var save = new FleetSaveData { Vehicles = new List<BusVehicleData>(vehicles) };
            PlayerPrefs.SetString("ctt_bus_fleet", JsonUtility.ToJson(save));
            PlayerPrefs.Save();
        }

        private void LoadFromPrefs()
        {
            string json = PlayerPrefs.GetString("ctt_bus_fleet", "");
            if (string.IsNullOrEmpty(json)) return;
            FleetSaveData save = JsonUtility.FromJson<FleetSaveData>(json);
            if (save == null || save.Vehicles == null) return;
            for (int i = 0; i < save.Vehicles.Count; i++)
            {
                BusVehicleData vehicle = save.Vehicles[i];
                if (vehicle == null) continue;
                vehicles.Add(vehicle);
                CreateBusVisual(vehicle);
            }
        }

        private void CreateBusVisual(BusVehicleData vehicle)
        {
            var root = new GameObject(vehicle.Name);
            root.transform.SetParent(fleetRoot, false);
            busVisuals[vehicle.Id] = root.transform;

            CreatePart(root.transform, PrimitiveType.Cube, "Body", new Vector3(0f, 1.15f, 0f),
                new Vector3(2.25f, 1.65f, 5.4f), bodyMaterial);
            CreatePart(root.transform, PrimitiveType.Cube, "Front windshield", new Vector3(0f, 1.75f, 2.67f),
                new Vector3(1.78f, 0.78f, 0.06f), windowMaterial);
            CreatePart(root.transform, PrimitiveType.Cube, "Rear window", new Vector3(0f, 1.75f, -2.67f),
                new Vector3(1.78f, 0.72f, 0.06f), windowMaterial);
            for (int side = -1; side <= 1; side += 2)
            for (int window = 0; window < 3; window++)
            {
                float z = 1.55f - window * 1.35f;
                CreatePart(root.transform, PrimitiveType.Cube, "Side window",
                    new Vector3(side * 1.14f, 1.78f, z), new Vector3(0.055f, 0.72f, 1.05f), windowMaterial);
            }
            for (int side = -1; side <= 1; side += 2)
            for (int axle = -1; axle <= 1; axle += 2)
                CreatePart(root.transform, PrimitiveType.Cylinder, "Wheel",
                    new Vector3(side * 1.12f, 0.48f, axle * 1.72f),
                    new Vector3(0.72f, 0.22f, 0.72f), wheelMaterial, Quaternion.Euler(0f, 0f, 90f));

            root.SetActive(vehicle.AssignedRouteId != 0 && FindRoute(vehicle.AssignedRouteId) != null);
        }

        private void UpdateBusTransform(BusVehicleData vehicle, List<Vector3> path, float distance)
        {
            if (!busVisuals.TryGetValue(vehicle.Id, out Transform root)) return;
            if (!root.gameObject.activeSelf) root.gameObject.SetActive(true);

            Vector3 position = path[0];
            Vector3 direction = Vector3.forward;
            float remaining = distance;
            for (int i = 1; i < path.Count; i++)
            {
                Vector3 segment = path[i] - path[i - 1];
                float segmentLength = segment.magnitude;
                if (segmentLength <= 0.001f) continue;
                if (remaining <= segmentLength)
                {
                    float t = remaining / segmentLength;
                    position = Vector3.Lerp(path[i - 1], path[i], t);
                    direction = segment.normalized;
                    break;
                }
                remaining -= segmentLength;
            }

            root.position = new Vector3(position.x, 0.12f, position.z);
            direction.y = 0f;
            if (direction.sqrMagnitude > 0.001f)
                root.rotation = Quaternion.LookRotation(direction, Vector3.up);
        }

        private void ProcessNearbyStops(BusVehicleData vehicle, BusRouteData route)
        {
            if (stopManager == null || route.StopIds == null) return;
            Transform busTransform;
            if (!busVisuals.TryGetValue(vehicle.Id, out busTransform) || !busTransform.gameObject.activeSelf) return;

            int nearbyStopId = 0;
            IReadOnlyList<BusStopData> stops = stopManager.Stops;
            for (int i = 0; i < route.StopIds.Count; i++)
            {
                int stopId = route.StopIds[i];
                BusStopData stop = null;
                for (int s = 0; s < stops.Count; s++)
                    if (stops[s].Id == stopId) { stop = stops[s]; break; }
                if (stop != null && Vector3.Distance(busTransform.position, stop.Position) <= 4.5f)
                {
                    nearbyStopId = stopId;
                    break;
                }
            }

            if (nearbyStopId == 0)
            {
                if (vehicle.LastServicedStopId != 0)
                {
                    BusStopData lastStop = null;
                    for (int i = 0; i < stops.Count; i++)
                        if (stops[i].Id == vehicle.LastServicedStopId) { lastStop = stops[i]; break; }
                    if (lastStop == null || Vector3.Distance(busTransform.position, lastStop.Position) > 9f)
                        vehicle.LastServicedStopId = 0;
                }
                return;
            }

            if (vehicle.LastServicedStopId == nearbyStopId) return;
            vehicle.LastServicedStopId = nearbyStopId;
            if (stopManager.ProcessBusArrival(vehicle, route.StopIds, nearbyStopId, out int boarded, out int alighted)
                && (boarded > 0 || alighted > 0))
                SaveToPrefs();
        }

        private static float GetPathLength(List<Vector3> path)
        {
            float length = 0f;
            for (int i = 1; i < path.Count; i++)
                length += Vector3.Distance(path[i - 1], path[i]);
            return length;
        }

        private static void CreatePart(Transform parent, PrimitiveType type, string name,
            Vector3 position, Vector3 scale, Material material, Quaternion? rotation = null)
        {
            GameObject part = GameObject.CreatePrimitive(type);
            part.name = name;
            part.transform.SetParent(parent, false);
            part.transform.localPosition = position;
            part.transform.localScale = scale;
            if (rotation.HasValue) part.transform.localRotation = rotation.Value;
            part.GetComponent<Renderer>().sharedMaterial = material;
            Object.Destroy(part.GetComponent<Collider>());
        }

        private BusVehicleData FindVehicle(int id)
        {
            for (int i = 0; i < vehicles.Count; i++)
                if (vehicles[i].Id == id) return vehicles[i];
            return null;
        }

        private BusRouteData FindRoute(int id)
        {
            if (routeManager == null || id == 0) return null;
            IReadOnlyList<BusRouteData> routes = routeManager.Routes;
            for (int i = 0; i < routes.Count; i++)
                if (routes[i].Id == id) return routes[i];
            return null;
        }

        private static Material CreateMaterial(string name, Color color)
        {
            Shader shader = Shader.Find("Standard");
            if (shader == null) shader = Shader.Find("Universal Render Pipeline/Lit");
            if (shader == null) shader = Shader.Find("Sprites/Default");
            return new Material(shader) { name = name, color = color };
        }
    }
}
