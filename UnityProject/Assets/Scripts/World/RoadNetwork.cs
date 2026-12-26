using System;
using System.Collections.Generic;
using UnityEngine;

namespace CityTransportTycoon
{
    [Serializable]
    public sealed class RoadNode
    {
        public int Id;
        public Vector3 Position;
    }

    [Serializable]
    public sealed class RoadSegment
    {
        public int Id;
        public int StartNodeId;
        public int EndNodeId;
        public float Width;
        public string RoadType;
        public bool IsBidirectional;
        public float Length;
    }

    /// <summary>
    /// Runtime road graph. Intersections are nodes and streets between intersections are segments.
    /// The same graph will be populated by the OSM importer when the real city map is integrated.
    /// </summary>
    public sealed class RoadNetwork : MonoBehaviour
    {
        [SerializeField] private List<RoadNode> nodes = new List<RoadNode>();
        [SerializeField] private List<RoadSegment> segments = new List<RoadSegment>();

        private readonly Dictionary<int, RoadNode> nodeById = new Dictionary<int, RoadNode>();
        private readonly Dictionary<int, List<RoadSegment>> adjacency = new Dictionary<int, List<RoadSegment>>();

        public IReadOnlyList<RoadNode> Nodes => nodes;
        public IReadOnlyList<RoadSegment> Segments => segments;
        public int NodeCount => nodes.Count;
        public int SegmentCount => segments.Count;

        public void BuildDemoNetwork()
        {
            nodes.Clear();
            segments.Clear();
            nodeById.Clear();
            adjacency.Clear();

            const int blocksPerSide = 7;
            const float blockSize = 42f;
            float start = -(blocksPerSide * blockSize) * 0.5f;

            // One graph node at every street intersection.
            for (int x = 0; x <= blocksPerSide; x++)
            for (int z = 0; z <= blocksPerSide; z++)
            {
                int id = NodeId(x, z);
                AddNode(id, new Vector3(start + x * blockSize, 0.12f, start + z * blockSize));
            }

            // Connect adjacent intersections. Every segment is initially two-way.
            for (int x = 0; x <= blocksPerSide; x++)
            for (int z = 0; z <= blocksPerSide; z++)
            {
                if (x < blocksPerSide)
                    AddSegment(NodeId(x, z), NodeId(x + 1, z), 12f, "residential", true);
                if (z < blocksPerSide)
                    AddSegment(NodeId(x, z), NodeId(x, z + 1), 12f, "residential", true);
            }
        }

        public bool TryGetNode(int id, out RoadNode node) => nodeById.TryGetValue(id, out node);

        public RoadNode FindNearestNode(Vector3 position)
        {
            RoadNode nearest = null;
            float bestDistance = float.PositiveInfinity;
            for (int i = 0; i < nodes.Count; i++)
            {
                float distance = (nodes[i].Position - position).sqrMagnitude;
                if (distance < bestDistance)
                {
                    bestDistance = distance;
                    nearest = nodes[i];
                }
            }
            return nearest;
        }

        /// <summary>Finds a shortest route between two graph nodes using Dijkstra's algorithm.</summary>
        public bool TryFindPath(int startNodeId, int endNodeId, out List<Vector3> path)
        {
            path = new List<Vector3>();
            if (!nodeById.ContainsKey(startNodeId) || !nodeById.ContainsKey(endNodeId))
                return false;

            if (startNodeId == endNodeId)
            {
                path.Add(nodeById[startNodeId].Position);
                return true;
            }

            var distances = new Dictionary<int, float>();
            var previous = new Dictionary<int, int>();
            var unvisited = new HashSet<int>();

            for (int i = 0; i < nodes.Count; i++)
            {
                distances[nodes[i].Id] = float.PositiveInfinity;
                unvisited.Add(nodes[i].Id);
            }
            distances[startNodeId] = 0f;

            while (unvisited.Count > 0)
            {
                int current = -1;
                float currentDistance = float.PositiveInfinity;
                foreach (int candidate in unvisited)
                {
                    float distance = distances[candidate];
                    if (distance < currentDistance)
                    {
                        currentDistance = distance;
                        current = candidate;
                    }
                }

                if (current < 0 || float.IsPositiveInfinity(currentDistance))
                    break;
                if (current == endNodeId)
                    break;

                unvisited.Remove(current);
                if (!adjacency.TryGetValue(current, out var connected))
                    continue;

                for (int i = 0; i < connected.Count; i++)
                {
                    RoadSegment segment = connected[i];
                    int neighbor = segment.StartNodeId == current ? segment.EndNodeId : segment.StartNodeId;
                    if (!unvisited.Contains(neighbor))
                        continue;

                    float alternative = currentDistance + segment.Length;
                    if (alternative < distances[neighbor])
                    {
                        distances[neighbor] = alternative;
                        previous[neighbor] = current;
                    }
                }
            }

            if (!previous.ContainsKey(endNodeId))
                return false;

            var reversed = new List<int> { endNodeId };
            int step = endNodeId;
            while (step != startNodeId)
            {
                if (!previous.TryGetValue(step, out step))
                    return false;
                reversed.Add(step);
            }

            for (int i = reversed.Count - 1; i >= 0; i--)
                path.Add(nodeById[reversed[i]].Position);
            return true;
        }

        public bool TryFindPath(Vector3 start, Vector3 end, out List<Vector3> path)
        {
            RoadNode from = FindNearestNode(start);
            RoadNode to = FindNearestNode(end);
            if (from == null || to == null)
            {
                path = new List<Vector3>();
                return false;
            }
            return TryFindPath(from.Id, to.Id, out path);
        }

        private void AddNode(int id, Vector3 position)
        {
            var node = new RoadNode { Id = id, Position = position };
            nodes.Add(node);
            nodeById.Add(id, node);
            adjacency.Add(id, new List<RoadSegment>());
        }

        private void AddSegment(int startId, int endId, float width, string roadType, bool bidirectional)
        {
            Vector3 a = nodeById[startId].Position;
            Vector3 b = nodeById[endId].Position;
            var segment = new RoadSegment
            {
                Id = segments.Count,
                StartNodeId = startId,
                EndNodeId = endId,
                Width = width,
                RoadType = roadType,
                IsBidirectional = bidirectional,
                Length = Vector3.Distance(a, b)
            };
            segments.Add(segment);
            adjacency[startId].Add(segment);
            if (bidirectional)
                adjacency[endId].Add(segment);
        }

        private static int NodeId(int x, int z) => x * 1000 + z;
    }
}
