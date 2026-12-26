using System;
using System.Collections.Generic;
using System.Globalization;
using System.Xml;
using UnityEngine;

namespace CityTransportTycoon
{
    public static class OsmXmlImporter
    {
        private sealed class Node
        {
            public double Lat;
            public double Lon;
        }

        private sealed class Road
        {
            public string Type;
            public readonly List<long> Nodes = new List<long>();
        }

        public static int Import(string osmFilePath, Transform parent, Vector2d origin, float metersPerUnit = 1f)
        {
            if (string.IsNullOrWhiteSpace(osmFilePath) || !System.IO.File.Exists(osmFilePath))
                throw new ArgumentException("Arquivo OSM XML não encontrado.", nameof(osmFilePath));

            var nodes = new Dictionary<long, Node>();
            var roads = new List<Road>();

            using (var reader = XmlReader.Create(osmFilePath, new XmlReaderSettings { IgnoreComments = true, IgnoreWhitespace = true }))
            {
                Road currentRoad = null;
                bool isHighway = false;
                while (reader.Read())
                {
                    if (reader.NodeType == XmlNodeType.Element && reader.Name == "node")
                    {
                        long id = long.Parse(reader.GetAttribute("id"), CultureInfo.InvariantCulture);
                        nodes[id] = new Node
                        {
                            Lat = double.Parse(reader.GetAttribute("lat"), CultureInfo.InvariantCulture),
                            Lon = double.Parse(reader.GetAttribute("lon"), CultureInfo.InvariantCulture)
                        };
                    }
                    else if (reader.NodeType == XmlNodeType.Element && reader.Name == "way")
                    {
                        currentRoad = new Road();
                        isHighway = false;
                    }
                    else if (reader.NodeType == XmlNodeType.Element && reader.Name == "nd" && currentRoad != null)
                    {
                        currentRoad.Nodes.Add(long.Parse(reader.GetAttribute("ref"), CultureInfo.InvariantCulture));
                    }
                    else if (reader.NodeType == XmlNodeType.Element && reader.Name == "tag" && currentRoad != null &&
                             reader.GetAttribute("k") == "highway")
                    {
                        currentRoad.Type = reader.GetAttribute("v");
                        isHighway = true;
                    }
                    else if (reader.NodeType == XmlNodeType.EndElement && reader.Name == "way" && currentRoad != null)
                    {
                        if (isHighway && currentRoad.Nodes.Count >= 2) roads.Add(currentRoad);
                        currentRoad = null;
                    }
                }
            }

            var asphalt = MakeMaterial("OSM asphalt", new Color(0.12f, 0.13f, 0.14f), 0.92f);
            var pavement = MakeMaterial("OSM pavement", new Color(0.58f, 0.57f, 0.53f), 0.85f);
            int imported = 0;

            foreach (var road in roads)
            {
                var points = new List<Vector3>();
                foreach (long id in road.Nodes)
                {
                    if (!nodes.TryGetValue(id, out var node)) continue;
                    points.Add(Project(node.Lat, node.Lon, origin, metersPerUnit));
                }
                if (points.Count < 2) continue;

                float width = RoadWidth(road.Type);
                CreateRoadSurface(parent, points, width, asphalt, pavement, road.Type);
                imported++;
            }

            return imported;
        }

        private static Vector3 Project(double lat, double lon, Vector2d origin, float scale)
        {
            const double radius = 6378137.0;
            double latRad = lat * Math.PI / 180.0;
            double x = (lon - origin.y) * Math.PI / 180.0 * radius * Math.Cos(origin.x * Math.PI / 180.0);
            double z = (lat - origin.x) * Math.PI / 180.0 * radius;
            return new Vector3((float)x * scale, 0f, (float)z * scale);
        }

        private static float RoadWidth(string type)
        {
            switch (type)
            {
                case "motorway": case "trunk": return 14f;
                case "primary": return 12f;
                case "secondary": return 10f;
                case "tertiary": return 8f;
                case "residential": case "unclassified": return 7f;
                case "service": case "living_street": return 5f;
                default: return 6f;
            }
        }

        private static void CreateRoadSurface(Transform parent, List<Vector3> points, float roadWidth,
            Material asphalt, Material pavement, string roadType)
        {
            var vertices = new List<Vector3>();
            var triangles = new List<int>[3] { new List<int>(), new List<int>(), new List<int>() };

            for (int i = 0; i < points.Count; i++)
            {
                Vector3 direction = i == 0 ? points[1] - points[0] :
                    i == points.Count - 1 ? points[i] - points[i - 1] : points[i + 1] - points[i - 1];
                direction.y = 0f;
                if (direction.sqrMagnitude < 0.001f) continue;
                direction.Normalize();
                Vector3 side = new Vector3(-direction.z, 0f, direction.x);
                float sidewalkWidth = roadType == "motorway" ? 0f : 2.1f;
                float half = roadWidth * 0.5f;
                Vector3 center = points[i] + Vector3.up * 0.04f;

                vertices.Add(center - side * (half + sidewalkWidth));
                vertices.Add(center - side * half);
                vertices.Add(center + side * half);
                vertices.Add(center + side * (half + sidewalkWidth));

                if (i > 0)
                {
                    int a = vertices.Count - 8;
                    AddQuad(triangles[1], a, a + 1, a + 4, a + 5);
                    AddQuad(triangles[0], a + 1, a + 2, a + 5, a + 6);
                    AddQuad(triangles[2], a + 2, a + 3, a + 6, a + 7);
                }
            }

            if (vertices.Count < 8) return;
            var mesh = new Mesh { name = "OSM road and integrated sidewalks" };
            mesh.indexFormat = vertices.Count > 65000 ? UnityEngine.Rendering.IndexFormat.UInt32 : UnityEngine.Rendering.IndexFormat.UInt16;
            mesh.SetVertices(vertices);
            mesh.subMeshCount = 3;
            for (int s = 0; s < 3; s++) mesh.SetTriangles(triangles[s], s);
            mesh.RecalculateNormals();
            mesh.RecalculateBounds();

            var obj = new GameObject("OSM road - " + roadType);
            obj.transform.SetParent(parent, false);
            var filter = obj.AddComponent<MeshFilter>();
            filter.sharedMesh = mesh;
            var renderer = obj.AddComponent<MeshRenderer>();
            renderer.sharedMaterials = new[] { pavement, asphalt, pavement };
        }

        private static void AddQuad(List<int> target, int a, int b, int c, int d)
        {
            target.Add(a); target.Add(c); target.Add(b);
            target.Add(b); target.Add(c); target.Add(d);
        }

        private static Material MakeMaterial(string name, Color color, float smoothness)
        {
            var shader = Shader.Find("Standard");
            if (shader == null) shader = Shader.Find("Universal Render Pipeline/Lit");
            var material = new Material(shader) { name = name, color = color };
            if (material.HasProperty("_Glossiness")) material.SetFloat("_Glossiness", 1f - smoothness);
            return material;
        }
    }

    public struct Vector2d
    {
        public double x;
        public double y;
        public Vector2d(double latitude, double longitude) { x = latitude; y = longitude; }
    }
}
