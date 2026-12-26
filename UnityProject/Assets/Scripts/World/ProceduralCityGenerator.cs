using UnityEngine;

namespace CityTransportTycoon
{
    /// <summary>
    /// Minimal demo map: terrain and a clean road grid only.
    /// Buildings, sidewalks, trees and street furniture are intentionally disabled
    /// until their placement can be rebuilt against the road geometry.
    /// </summary>
    public static class ProceduralCityGenerator
    {
        private const int BlocksPerSide = 7;
        private const float BlockSize = 42f;
        private const float RoadWidth = 12f;
        private const float RoadY = -0.08f;

        public static void Generate(Transform parent, int seed)
        {
            var root = new GameObject("Generated City - Roads Only");
            root.transform.SetParent(parent, false);

            float citySize = BlocksPerSide * BlockSize;
            float start = -citySize * 0.5f;
            float extent = citySize + RoadWidth;

            Material ground = CreateMaterial("Ground - neutral", new Color(0.25f, 0.29f, 0.25f));
            Material asphalt = CreateMaterial("Road - asphalt", new Color(0.105f, 0.12f, 0.13f));

            CreateCube("Terrain", new Vector3(0f, -0.65f, 0f),
                new Vector3(extent + 80f, 1f, extent + 80f), ground, root.transform);

            // Build one continuous mesh. Each street segment ends at the edge of
            // an intersection, so no road surfaces overlap or cross at different heights.
            var vertices = new System.Collections.Generic.List<Vector3>();
            var triangles = new System.Collections.Generic.List<int>();

            for (int x = 0; x <= BlocksPerSide; x++)
            for (int z = 0; z <= BlocksPerSide; z++)
            {
                float px = start + x * BlockSize;
                float pz = start + z * BlockSize;

                // Intersection square.
                AddQuad(vertices, triangles,
                    new Vector3(px - RoadWidth * 0.5f, RoadY, pz - RoadWidth * 0.5f),
                    new Vector3(px + RoadWidth * 0.5f, RoadY, pz - RoadWidth * 0.5f),
                    new Vector3(px + RoadWidth * 0.5f, RoadY, pz + RoadWidth * 0.5f),
                    new Vector3(px - RoadWidth * 0.5f, RoadY, pz + RoadWidth * 0.5f));

                // Horizontal segment to the next intersection.
                if (x < BlocksPerSide)
                {
                    float nextX = px + BlockSize;
                    AddQuad(vertices, triangles,
                        new Vector3(px + RoadWidth * 0.5f, RoadY, pz - RoadWidth * 0.5f),
                        new Vector3(nextX - RoadWidth * 0.5f, RoadY, pz - RoadWidth * 0.5f),
                        new Vector3(nextX - RoadWidth * 0.5f, RoadY, pz + RoadWidth * 0.5f),
                        new Vector3(px + RoadWidth * 0.5f, RoadY, pz + RoadWidth * 0.5f));
                }

                // Vertical segment to the next intersection.
                if (z < BlocksPerSide)
                {
                    float nextZ = pz + BlockSize;
                    AddQuad(vertices, triangles,
                        new Vector3(px - RoadWidth * 0.5f, RoadY, pz + RoadWidth * 0.5f),
                        new Vector3(px + RoadWidth * 0.5f, RoadY, pz + RoadWidth * 0.5f),
                        new Vector3(px + RoadWidth * 0.5f, RoadY, nextZ - RoadWidth * 0.5f),
                        new Vector3(px - RoadWidth * 0.5f, RoadY, nextZ - RoadWidth * 0.5f));
                }
            }

            var roadMesh = new Mesh { name = "Continuous Road Grid" };
            roadMesh.indexFormat = vertices.Count > 65000
                ? UnityEngine.Rendering.IndexFormat.UInt32
                : UnityEngine.Rendering.IndexFormat.UInt16;
            roadMesh.SetVertices(vertices);
            roadMesh.SetTriangles(triangles, 0);
            roadMesh.RecalculateNormals();
            roadMesh.RecalculateBounds();

            var roadObject = new GameObject("Road Network - Surface");
            roadObject.transform.SetParent(root.transform, false);
            var filter = roadObject.AddComponent<MeshFilter>();
            filter.sharedMesh = roadMesh;
            var renderer = roadObject.AddComponent<MeshRenderer>();
            renderer.sharedMaterial = asphalt;
        }

        private static void AddQuad(
            System.Collections.Generic.List<Vector3> vertices,
            System.Collections.Generic.List<int> triangles,
            Vector3 a, Vector3 b, Vector3 c, Vector3 d)
        {
            int index = vertices.Count;
            vertices.Add(a);
            vertices.Add(b);
            vertices.Add(c);
            vertices.Add(d);
            triangles.Add(index);
            triangles.Add(index + 2);
            triangles.Add(index + 1);
            triangles.Add(index);
            triangles.Add(index + 3);
            triangles.Add(index + 2);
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

        private static Material CreateMaterial(string name, Color color)
        {
            Shader shader = Shader.Find("Universal Render Pipeline/Lit");
            if (shader == null) shader = Shader.Find("Standard");
            return new Material(shader) { name = name, color = color };
        }
    }
}