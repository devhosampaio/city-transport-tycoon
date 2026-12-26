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
            LoadFromPrefs();
        }

        public void ClearForNewGame()
        {
            IsPlacementMode = false;
            stops.Clear();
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

            if (distance > segment.Width * 0.5f + 3.5f)
            {
                message = "A parada precisa ser posicionada junto a uma rua.";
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
            letter.font = Resources.GetBuiltinResource<Font>("Arial.ttf");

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
            label.font = Resources.GetBuiltinResource<Font>("Arial.ttf");
        }

        private static Material CreateMaterial(string name, Color color)
        {
            Shader shader = Shader.Find("Standard");
            if (shader == null) shader = Shader.Find("Universal Render Pipeline/Lit");
            return new Material(shader) { name = name, color = color };
        }
    }
}
