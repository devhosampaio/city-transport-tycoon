using System.Collections.Generic;
using UnityEngine;

namespace CityTransportTycoon
{
    /// <summary>
    /// Procedural demonstration district. Roads are generated as one continuous
    /// surface; sidewalks are block rings and buildings/props stay inside each block.
    /// </summary>
    public static class ProceduralCityGenerator
    {
        private const int BlocksPerSide = 7;
        private const float BlockSize = 42f;
        private const float RoadWidth = 12f;
        private const float RoadY = -0.08f;
        private const float SidewalkWidth = 2.2f;

        public static void Generate(Transform parent, int seed)
        {
            var root = new GameObject("Generated City - Demo District");
            root.transform.SetParent(parent, false);

            float citySize = BlocksPerSide * BlockSize;
            float start = -citySize * 0.5f;
            float extent = citySize + RoadWidth;
            var random = new System.Random(seed);

            Material ground = CreateMaterial("Ground - muted green", new Color(0.25f, 0.30f, 0.25f));
            Material asphalt = CreateMaterial("Road - asphalt", new Color(0.105f, 0.12f, 0.13f));
            Material sidewalk = CreateMaterial("Sidewalk - concrete", new Color(0.48f, 0.49f, 0.46f));
            Material curb = CreateMaterial("Curb - pale concrete", new Color(0.67f, 0.67f, 0.62f));
            Material lanePaint = CreateMaterial("Road markings", new Color(0.82f, 0.81f, 0.72f));
            Material[] buildingMats =
            {
                CreateMaterial("Facade - sand", new Color(0.72f, 0.62f, 0.48f)),
                CreateMaterial("Facade - warm white", new Color(0.78f, 0.77f, 0.69f)),
                CreateMaterial("Facade - terracotta", new Color(0.60f, 0.39f, 0.30f)),
                CreateMaterial("Facade - light gray", new Color(0.57f, 0.60f, 0.59f)),
                CreateMaterial("Facade - pale yellow", new Color(0.75f, 0.68f, 0.48f))
            };
            Material roofMat = CreateMaterial("Roof - dark", new Color(0.24f, 0.25f, 0.24f));
            Material glass = CreateMaterial("Windows - blue gray", new Color(0.16f, 0.25f, 0.29f));
            Material doorMat = CreateMaterial("Doors - dark wood", new Color(0.25f, 0.19f, 0.14f));
            Material metal = CreateMaterial("Street furniture - graphite", new Color(0.16f, 0.18f, 0.18f));
            Material foliage = CreateMaterial("Trees - foliage", new Color(0.20f, 0.36f, 0.22f));
            Material trunk = CreateMaterial("Trees - trunk", new Color(0.30f, 0.21f, 0.14f));

            CreateCube("Terrain", new Vector3(0f, -0.65f, 0f),
                new Vector3(extent + 80f, 1f, extent + 80f), ground, root.transform);

            // Road network: a single mesh, with intersection squares and connecting streets.
            var roadVertices = new List<Vector3>();
            var roadTriangles = new List<int>();
            var markingVertices = new List<Vector3>();
            var markingTriangles = new List<int>();

            for (int x = 0; x <= BlocksPerSide; x++)
            for (int z = 0; z <= BlocksPerSide; z++)
            {
                float px = start + x * BlockSize;
                float pz = start + z * BlockSize;
                AddQuad(roadVertices, roadTriangles,
                    new Vector3(px - RoadWidth * .5f, RoadY, pz - RoadWidth * .5f),
                    new Vector3(px + RoadWidth * .5f, RoadY, pz - RoadWidth * .5f),
                    new Vector3(px + RoadWidth * .5f, RoadY, pz + RoadWidth * .5f),
                    new Vector3(px - RoadWidth * .5f, RoadY, pz + RoadWidth * .5f));

                if (x < BlocksPerSide)
                {
                    float nx = px + BlockSize;
                    AddQuad(roadVertices, roadTriangles,
                        new Vector3(px + RoadWidth * .5f, RoadY, pz - RoadWidth * .5f),
                        new Vector3(nx - RoadWidth * .5f, RoadY, pz - RoadWidth * .5f),
                        new Vector3(nx - RoadWidth * .5f, RoadY, pz + RoadWidth * .5f),
                        new Vector3(px + RoadWidth * .5f, RoadY, pz + RoadWidth * .5f));
                    AddDashedLine(markingVertices, markingTriangles,
                        new Vector3(px + RoadWidth * .5f, RoadY + .025f, pz),
                        new Vector3(nx - RoadWidth * .5f, RoadY + .025f, pz));
                    CreateStreetLamp(root.transform, new Vector3(px + BlockSize * .5f, 0f, pz + RoadWidth * .5f + 1.1f), metal);
                }

                if (z < BlocksPerSide)
                {
                    float nz = pz + BlockSize;
                    AddQuad(roadVertices, roadTriangles,
                        new Vector3(px - RoadWidth * .5f, RoadY, pz + RoadWidth * .5f),
                        new Vector3(px + RoadWidth * .5f, RoadY, pz + RoadWidth * .5f),
                        new Vector3(px + RoadWidth * .5f, RoadY, nz - RoadWidth * .5f),
                        new Vector3(px - RoadWidth * .5f, RoadY, nz - RoadWidth * .5f));
                    AddDashedLine(markingVertices, markingTriangles,
                        new Vector3(px, RoadY + .025f, pz + RoadWidth * .5f),
                        new Vector3(px, RoadY + .025f, nz - RoadWidth * .5f));
                    CreateStreetLamp(root.transform, new Vector3(px + RoadWidth * .5f + 1.1f, 0f, pz + BlockSize * .5f), metal);
                }
            }

            CreateMeshObject("Road Network - Surface", roadVertices, roadTriangles, asphalt, root.transform);
            CreateMeshObject("Dashed Center Lines", markingVertices, markingTriangles, lanePaint, root.transform);

            // Each block owns its own non-overlapping four-piece sidewalk ring.
            for (int x = 0; x < BlocksPerSide; x++)
            for (int z = 0; z < BlocksPerSide; z++)
            {
                float left = start + x * BlockSize + RoadWidth * .5f;
                float right = start + (x + 1) * BlockSize - RoadWidth * .5f;
                float bottom = start + z * BlockSize + RoadWidth * .5f;
                float top = start + (z + 1) * BlockSize - RoadWidth * .5f;
                BuildSidewalkRing(left, right, bottom, top, sidewalk, curb, root.transform);

                // Four small-to-medium buildings per block, kept within the inner lot.
                // Two buildings per block leave breathing room around the sidewalks.
                for (int building = 0; building < 2; building++)
                {
                    float width = 8.0f + (float)random.NextDouble() * 1.5f;
                    float depth = 8.0f + (float)random.NextDouble() * 1.5f;
                    float height = 7.5f + (float)random.NextDouble() * 15f;
                    float sign = building == 0 ? -1f : 1f;
                    Vector3 position = new Vector3((left + right) * .5f + sign * 6.7f,
                        0f, (bottom + top) * .5f + sign * 6.7f);
                    BuildBuilding(root.transform, position, width, depth, height,
                        buildingMats[random.Next(buildingMats.Length)], roofMat, glass, doorMat);
                }

                // A few trees in the block's sidewalk planting corners, away from drive lanes.
                CreateTree(root.transform, new Vector3(left + 1.15f, 0f, bottom + 1.15f), foliage, trunk);
                CreateTree(root.transform, new Vector3(right - 1.15f, 0f, top - 1.15f), foliage, trunk);
            }
        }

        private static void BuildSidewalkRing(float left, float right, float bottom, float top,
            Material sidewalk, Material curb, Transform parent)
        {
            float innerLeft = left + SidewalkWidth;
            float innerRight = right - SidewalkWidth;
            float innerBottom = bottom + SidewalkWidth;
            float innerTop = top - SidewalkWidth;
            float y = 0.015f;

            var v = new List<Vector3>();
            var t = new List<int>();
            // Left and right strips run the full depth; top and bottom fit between them.
            AddQuad(v, t, new Vector3(left, y, bottom), new Vector3(innerLeft, y, bottom),
                new Vector3(innerLeft, y, top), new Vector3(left, y, top));
            AddQuad(v, t, new Vector3(innerRight, y, bottom), new Vector3(right, y, bottom),
                new Vector3(right, y, top), new Vector3(innerRight, y, top));
            AddQuad(v, t, new Vector3(innerLeft, y, bottom), new Vector3(innerRight, y, bottom),
                new Vector3(innerRight, y, innerBottom), new Vector3(innerLeft, y, innerBottom));
            AddQuad(v, t, new Vector3(innerLeft, y, innerTop), new Vector3(innerRight, y, innerTop),
                new Vector3(innerRight, y, top), new Vector3(innerLeft, y, top));
            CreateMeshObject("Block Sidewalk", v, t, sidewalk, parent);

            // Narrow curb edges follow the road-facing outside perimeter.
            CreateCube("Curb", new Vector3((left + right) * .5f, .11f, bottom),
                new Vector3(right - left, .18f, .22f), curb, parent);
            CreateCube("Curb", new Vector3((left + right) * .5f, .11f, top),
                new Vector3(right - left, .18f, .22f), curb, parent);
            CreateCube("Curb", new Vector3(left, .11f, (bottom + top) * .5f),
                new Vector3(.22f, .18f, top - bottom), curb, parent);
            CreateCube("Curb", new Vector3(right, .11f, (bottom + top) * .5f),
                new Vector3(.22f, .18f, top - bottom), curb, parent);
        }

        private static void BuildBuilding(Transform parent, Vector3 position, float width, float depth,
            float height, Material facade, Material roof, Material glass, Material door)
        {
            float groundY = .04f;
            CreateCube("Demo Building - Facade",
                position + new Vector3(0f, height * .5f + groundY, 0f),
                new Vector3(width, height, depth), facade, parent);
            CreateCube("Flat Roof",
                position + new Vector3(0f, height + groundY + .12f, 0f),
                new Vector3(width + .25f, .24f, depth + .25f), roof, parent);

            // Front facade faces the nearest street along the negative Z direction.
            int floors = Mathf.Max(2, Mathf.FloorToInt(height / 3f));
            int columns = width > 8.5f ? 3 : 2;
            for (int floor = 0; floor < floors; floor++)
            for (int col = 0; col < columns; col++)
            {
                float wx = position.x - width * .5f + width * (col + 1f) / (columns + 1f);
                float wy = groundY + 1.6f + floor * 2.7f;
                if (wy > height + groundY - .7f) continue;
                CreateCube("Facade Window", new Vector3(wx, wy, position.z - depth * .5f - .012f),
                    new Vector3(.82f, 1.05f, .07f), glass, parent);
            }
            CreateCube("Entrance Door",
                new Vector3(position.x, groundY + 1.05f, position.z - depth * .5f - .025f),
                new Vector3(.95f, 2.05f, .09f), door, parent);
        }

        private static void CreateStreetLamp(Transform parent, Vector3 position, Material metal)
        {
            CreateCylinder("Street Lamp Pole", position + Vector3.up * 2.35f,
                .10f, 4.7f, metal, parent);
            CreateCube("Street Lamp Arm", position + new Vector3(.42f, 4.55f, 0f),
                new Vector3(.9f, .09f, .09f), metal, parent);
            CreateCube("Street Lamp Head", position + new Vector3(.83f, 4.42f, 0f),
                new Vector3(.48f, .16f, .28f), metal, parent);
        }

        private static void CreateTree(Transform parent, Vector3 position, Material foliage, Material trunk)
        {
            CreateCylinder("Tree Trunk", position + Vector3.up * .85f, .22f, 1.7f, trunk, parent);
            var crown = GameObject.CreatePrimitive(PrimitiveType.Sphere);
            crown.name = "Tree Crown";
            crown.transform.SetParent(parent, false);
            crown.transform.localPosition = position + Vector3.up * 2.65f;
            crown.transform.localScale = new Vector3(2.5f, 2.7f, 2.5f);
            crown.GetComponent<Renderer>().sharedMaterial = foliage;
            Object.Destroy(crown.GetComponent<Collider>());
        }

        private static void AddDashedLine(List<Vector3> vertices, List<int> triangles, Vector3 a, Vector3 b)
        {
            Vector3 direction = (b - a).normalized;
            float length = Vector3.Distance(a, b);
            const float dash = 2.2f;
            const float gap = 2.0f;
            for (float d = 3f; d < length - 3f; d += dash + gap)
            {
                float end = Mathf.Min(d + dash, length - 3f);
                Vector3 p = a + direction * d;
                Vector3 q = a + direction * end;
                Vector3 side = Vector3.Cross(Vector3.up, direction).normalized * .075f;
                AddQuad(vertices, triangles, p - side, q - side, q + side, p + side);
            }
        }

        private static void CreateMeshObject(string name, List<Vector3> vertices, List<int> triangles,
            Material material, Transform parent)
        {
            if (vertices.Count == 0) return;
            var mesh = new Mesh { name = name };
            mesh.indexFormat = vertices.Count > 65000
                ? UnityEngine.Rendering.IndexFormat.UInt32
                : UnityEngine.Rendering.IndexFormat.UInt16;
            mesh.SetVertices(vertices);
            mesh.SetTriangles(triangles, 0);
            mesh.RecalculateNormals();
            mesh.RecalculateBounds();
            var obj = new GameObject(name);
            obj.transform.SetParent(parent, false);
            obj.AddComponent<MeshFilter>().sharedMesh = mesh;
            obj.AddComponent<MeshRenderer>().sharedMaterial = material;
        }

        private static void AddQuad(List<Vector3> vertices, List<int> triangles,
            Vector3 a, Vector3 b, Vector3 c, Vector3 d)
        {
            int i = vertices.Count;
            vertices.Add(a); vertices.Add(b); vertices.Add(c); vertices.Add(d);
            triangles.Add(i); triangles.Add(i + 2); triangles.Add(i + 1);
            triangles.Add(i); triangles.Add(i + 3); triangles.Add(i + 2);
        }

        private static GameObject CreateCube(string name, Vector3 position, Vector3 scale,
            Material material, Transform parent)
        {
            var obj = GameObject.CreatePrimitive(PrimitiveType.Cube);
            obj.name = name;
            obj.transform.SetParent(parent, false);
            obj.transform.localPosition = position;
            obj.transform.localScale = scale;
            obj.GetComponent<Renderer>().sharedMaterial = material;
            return obj;
        }

        private static GameObject CreateCylinder(string name, Vector3 position, float radius,
            float height, Material material, Transform parent)
        {
            var obj = GameObject.CreatePrimitive(PrimitiveType.Cylinder);
            obj.name = name;
            obj.transform.SetParent(parent, false);
            obj.transform.localPosition = position;
            obj.transform.localScale = new Vector3(radius * 2f, height * .5f, radius * 2f);
            obj.GetComponent<Renderer>().sharedMaterial = material;
            return obj;
        }

        private static Material CreateMaterial(string name, Color color)
        {
            Shader shader = Shader.Find("Universal Render Pipeline/Lit");
            if (shader == null) shader = Shader.Find("Standard");
            return new Material(shader) { name = name, color = color };
        }
    }
}