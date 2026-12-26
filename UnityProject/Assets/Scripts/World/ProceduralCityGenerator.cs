using UnityEngine;

namespace CityTransportTycoon
{
    public static class ProceduralCityGenerator
    {
        private const int BlocksPerSide = 7;
        private const float BlockSize = 42f;
        private const float RoadWidth = 12f;

        public static void Generate(Transform parent, int seed)
        {
            var root = new GameObject("Generated City - Demo");
            root.transform.SetParent(parent, false);
            var random = new System.Random(seed);

            var ground = CreateMaterial("Ground - grass", new Color(0.30f, 0.39f, 0.27f), 0.95f);
            var asphalt = CreateMaterial("Road - asphalt", new Color(0.105f, 0.12f, 0.13f), 0.92f);
            var sidewalk = CreateMaterial("Sidewalk - concrete", new Color(0.57f, 0.57f, 0.53f), 0.82f);
            var concrete = CreateMaterial("Building - concrete", new Color(0.72f, 0.69f, 0.62f), 0.82f);
            var glass = CreateMaterial("Building - glass", new Color(0.20f, 0.34f, 0.40f), 0.28f);
            var roof = CreateMaterial("Building - roof", new Color(0.27f, 0.25f, 0.23f), 0.9f);
            var vegetation = CreateMaterial("Trees - foliage", new Color(0.17f, 0.34f, 0.19f), 0.9f);
            var trunk = CreateMaterial("Trees - trunk", new Color(0.28f, 0.19f, 0.12f), 1f);

            CreateCube("Terrain", new Vector3(0f, -0.65f, 0f),
                new Vector3(BlocksPerSide * BlockSize + 80f, 1f, BlocksPerSide * BlockSize + 80f), ground, root.transform);

            float citySize = BlocksPerSide * BlockSize;
            float start = -citySize * 0.5f;

            for (int i = 0; i <= BlocksPerSide; i++)
            {
                float p = start + i * BlockSize;
                CreateCube("Street - horizontal", new Vector3(0f, -0.08f, p),
                    new Vector3(citySize + RoadWidth, 0.16f, RoadWidth), asphalt, root.transform);
                CreateCube("Sidewalk - horizontal north", new Vector3(0f, 0.015f, p + RoadWidth * 0.5f + 1.8f),
                    new Vector3(citySize + RoadWidth, 0.22f, 3.6f), sidewalk, root.transform);
                CreateCube("Sidewalk - horizontal south", new Vector3(0f, 0.015f, p - RoadWidth * 0.5f - 1.8f),
                    new Vector3(citySize + RoadWidth, 0.22f, 3.6f), sidewalk, root.transform);

                CreateCube("Street - vertical", new Vector3(p, -0.075f, 0f),
                    new Vector3(RoadWidth, 0.17f, citySize + RoadWidth), asphalt, root.transform);
                CreateCube("Sidewalk - vertical east", new Vector3(p + RoadWidth * 0.5f + 1.8f, 0.02f, 0f),
                    new Vector3(3.6f, 0.22f, citySize + RoadWidth), sidewalk, root.transform);
                CreateCube("Sidewalk - vertical west", new Vector3(p - RoadWidth * 0.5f - 1.8f, 0.02f, 0f),
                    new Vector3(3.6f, 0.22f, citySize + RoadWidth), sidewalk, root.transform);
            }

            for (int x = 0; x < BlocksPerSide; x++)
            for (int z = 0; z < BlocksPerSide; z++)
            {
                float cx = start + x * BlockSize + BlockSize * 0.5f;
                float cz = start + z * BlockSize + BlockSize * 0.5f;
                int buildings = random.Next(2, 5);

                for (int b = 0; b < buildings; b++)
                {
                    float width = 8f + (float)random.NextDouble() * 10f;
                    float depth = 9f + (float)random.NextDouble() * 10f;
                    float height = 7f + (float)random.NextDouble() * 32f;
                    float px = cx + ((float)random.NextDouble() - 0.5f) * 20f;
                    float pz = cz + ((float)random.NextDouble() - 0.5f) * 20f;
                    var material = random.NextDouble() > 0.32 ? concrete : glass;
                    var building = CreateCube("Procedural building", new Vector3(px, height * 0.5f, pz),
                        new Vector3(width, height, depth), material, root.transform);
                    building.transform.rotation = Quaternion.Euler(0f, random.Next(0, 4) * 90f, 0f);
                    CreateCube("Flat roof", new Vector3(px, height + 0.12f, pz),
                        new Vector3(width + 0.25f, 0.25f, depth + 0.25f), roof, root.transform);
                }

                if (random.NextDouble() > 0.28)
                {
                    float tx = cx + ((float)random.NextDouble() - 0.5f) * 25f;
                    float tz = cz + ((float)random.NextDouble() - 0.5f) * 25f;
                    CreateCube("Tree trunk", new Vector3(tx, 2f, tz), new Vector3(0.7f, 4f, 0.7f), trunk, root.transform);
                    var crown = GameObject.CreatePrimitive(PrimitiveType.Sphere);
                    crown.name = "Tree canopy";
                    crown.transform.SetParent(root.transform, false);
                    crown.transform.position = new Vector3(tx, 5.1f, tz);
                    crown.transform.localScale = new Vector3(4.5f, 5f, 4.5f);
                    crown.GetComponent<Renderer>().sharedMaterial = vegetation;
                }
            }
        }

        private static GameObject CreateCube(string name, Vector3 position, Vector3 scale, Material material, Transform parent)
        {
            var obj = GameObject.CreatePrimitive(PrimitiveType.Cube);
            obj.name = name;
            obj.transform.SetParent(parent, false);
            obj.transform.position = position;
            obj.transform.localScale = scale;
            obj.GetComponent<Renderer>().sharedMaterial = material;
            return obj;
        }

        private static Material CreateMaterial(string name, Color color, float smoothness)
        {
            var shader = Shader.Find("Standard");
            if (shader == null) shader = Shader.Find("Universal Render Pipeline/Lit");
            var material = new Material(shader) { name = name, color = color };
            if (material.HasProperty("_Glossiness")) material.SetFloat("_Glossiness", 1f - smoothness);
            if (material.HasProperty("_Smoothness")) material.SetFloat("_Smoothness", 1f - smoothness);
            return material;
        }
    }
}
