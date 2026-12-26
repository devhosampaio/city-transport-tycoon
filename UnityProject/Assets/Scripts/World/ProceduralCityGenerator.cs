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
            var concrete = CreateMaterial("Building - plaster", new Color(0.72f, 0.69f, 0.62f), 0.82f);
            var warmPaint = CreateMaterial("Building - warm paint", new Color(0.72f, 0.48f, 0.31f), 0.82f);
            var coolPaint = CreateMaterial("Building - cool paint", new Color(0.48f, 0.61f, 0.62f), 0.82f);
            var glass = CreateMaterial("Building - window glass", new Color(0.10f, 0.22f, 0.28f), 0.25f);
            var windowFrame = CreateMaterial("Building - window frames", new Color(0.83f, 0.81f, 0.72f), 0.72f);
            var doorMaterial = CreateMaterial("Building - doors", new Color(0.25f, 0.17f, 0.12f), 0.8f);
            var asphaltMarking = CreateMaterial("Road - markings", new Color(0.83f, 0.81f, 0.69f), 0.8f);
            var vegetation = CreateMaterial("Trees - foliage", new Color(0.17f, 0.34f, 0.19f), 0.9f);
            var trunk = CreateMaterial("Trees - trunk", new Color(0.28f, 0.19f, 0.12f), 1f);
            var lampMaterial = CreateMaterial("Street furniture - lamp", new Color(0.12f, 0.14f, 0.15f), 0.7f);
            var lampGlow = CreateMaterial("Street furniture - lamp glass", new Color(1f, 0.83f, 0.55f), 0.25f);

            float citySize = BlocksPerSide * BlockSize;
            float start = -citySize * 0.5f;
            CreateCube("Terrain", new Vector3(0f, -0.65f, 0f),
                new Vector3(citySize + 80f, 1f, citySize + 80f), ground, root.transform);

            // Streets, sidewalks and dashed center lines.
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

                for (float mark = start + 7f; mark < start + citySize - 4f; mark += 12f)
                {
                    CreateCube("Road marking - horizontal", new Vector3(mark, 0.012f, p),
                        new Vector3(5f, 0.025f, 0.16f), asphaltMarking, root.transform);
                    CreateCube("Road marking - vertical", new Vector3(p, 0.012f, mark),
                        new Vector3(0.16f, 0.025f, 5f), asphaltMarking, root.transform);
                }

                // Crosswalk stripes at each intersection.
                for (int stripe = -3; stripe <= 3; stripe++)
                {
                    CreateCube("Crosswalk - horizontal", new Vector3(p + stripe * 0.85f, 0.025f, p + 4.35f),
                        new Vector3(0.48f, 0.035f, 2.2f), asphaltMarking, root.transform);
                    CreateCube("Crosswalk - vertical", new Vector3(p + 4.35f, 0.025f, p + stripe * 0.85f),
                        new Vector3(2.2f, 0.035f, 0.48f), asphaltMarking, root.transform);
                }
            }

            for (int x = 0; x < BlocksPerSide; x++)
            for (int z = 0; z < BlocksPerSide; z++)
            {
                float cx = start + x * BlockSize + BlockSize * 0.5f;
                float cz = start + z * BlockSize + BlockSize * 0.5f;
                // Divide cada quadra em quatro lotes fixos. As dimensões e posições
                // ficam limitadas ao lote, evitando que fachadas atravessem outros prédios
                // ou avancem sobre calçadas e ruas.
                int buildings = random.Next(2, 5);
                int[,] lotOrder = { { 0, 0 }, { 1, 0 }, { 0, 1 }, { 1, 1 } };
                // Embaralha a ordem para variar quais lotes ficam ocupados.
                for (int i = 3; i > 0; i--)
                {
                    int j = random.Next(0, i + 1);
                    int tempX = lotOrder[i, 0];
                    int tempZ = lotOrder[i, 1];
                    lotOrder[i, 0] = lotOrder[j, 0];
                    lotOrder[i, 1] = lotOrder[j, 1];
                    lotOrder[j, 0] = tempX;
                    lotOrder[j, 1] = tempZ;
                }

                for (int b = 0; b < buildings; b++)
                {
                    int lotX = lotOrder[b, 0];
                    int lotZ = lotOrder[b, 1];
                    float lotCenterX = (lotX == 0 ? -5.1f : 5.1f);
                    float lotCenterZ = (lotZ == 0 ? -5.1f : 5.1f);
                    float width = 6.2f + (float)random.NextDouble() * 1.5f;
                    float depth = 6.2f + (float)random.NextDouble() * 1.5f;
                    float height = 7f + (float)random.NextDouble() * 32f;
                    float px = cx + lotCenterX + ((float)random.NextDouble() - 0.5f) * 0.7f;
                    float pz = cz + lotCenterZ + ((float)random.NextDouble() - 0.5f) * 0.7f;
                    Material facade = random.Next(0, 3) == 0 ? warmPaint :
                        (random.Next(0, 2) == 0 ? coolPaint : concrete);

                    var building = CreateCube("Building", new Vector3(px, height * 0.5f, pz),
                        new Vector3(width, height, depth), facade, root.transform);
                    building.transform.rotation = Quaternion.Euler(0f, random.Next(0, 4) * 90f, 0f);

                    // Windows and frames on the street-facing facade.
                    int columns = Mathf.Clamp(Mathf.FloorToInt(width / 2.5f), 2, 5);
                    int rows = Mathf.Clamp(Mathf.FloorToInt((height - 2f) / 3.1f), 1, 8);
                    float windowWidth = Mathf.Min(1.15f, (width - 1.4f) / columns * 0.62f);
                    float windowHeight = Mathf.Min(1.65f, (height - 2f) / rows * 0.58f);
                    for (int row = 0; row < rows; row++)
                    for (int col = 0; col < columns; col++)
                    {
                        float wx = -width * 0.5f + (col + 0.5f) * width / columns;
                        float wy = 1.65f + row * ((height - 2.2f) / rows);
                        CreateLocalCube("Window frame", building.transform,
                            new Vector3(wx, wy, -depth * 0.5f - 0.055f),
                            new Vector3(windowWidth + 0.18f, windowHeight + 0.18f, 0.09f), windowFrame);
                        CreateLocalCube("Window glass", building.transform,
                            new Vector3(wx, wy, -depth * 0.5f - 0.11f),
                            new Vector3(windowWidth, windowHeight, 0.055f), glass);
                    }

                    CreateLocalCube("Entrance door", building.transform,
                        new Vector3(0f, 1.05f, -depth * 0.5f - 0.07f),
                        new Vector3(1.1f, 2.1f, 0.12f), doorMaterial);

                    if (height < 15f && random.NextDouble() > 0.45)
                    {
                        Material awning = random.Next(0, 2) == 0 ? warmPaint : coolPaint;
                        CreateLocalCube("Shop awning", building.transform,
                            new Vector3(0f, 2.8f, -depth * 0.5f - 0.65f),
                            new Vector3(width * 0.72f, 0.28f, 1.25f), awning);
                    }
                }

                // Street trees and a simple lamp on the block frontage.
                if (random.NextDouble() > 0.18)
                {
                    float tx = cx + ((float)random.NextDouble() - 0.5f) * 23f;
                    float tz = cz + ((float)random.NextDouble() - 0.5f) * 23f;
                    CreateCube("Tree trunk", new Vector3(tx, 1.8f, tz),
                        new Vector3(0.55f, 3.6f, 0.55f), trunk, root.transform);
                    var crown = GameObject.CreatePrimitive(PrimitiveType.Sphere);
                    crown.name = "Tree canopy";
                    crown.transform.SetParent(root.transform, false);
                    crown.transform.position = new Vector3(tx, 4.25f, tz);
                    crown.transform.localScale = new Vector3(3.8f, 4.2f, 3.8f);
                    crown.GetComponent<Renderer>().sharedMaterial = vegetation;
                }

                float lampX = cx - 14f;
                float lampZ = cz - 14f;
                CreateCube("Street lamp pole", new Vector3(lampX, 2.6f, lampZ),
                    new Vector3(0.16f, 5.2f, 0.16f), lampMaterial, root.transform);
                CreateCube("Street lamp arm", new Vector3(lampX + 0.7f, 5.05f, lampZ),
                    new Vector3(1.5f, 0.13f, 0.13f), lampMaterial, root.transform);
                CreateCube("Street lamp head", new Vector3(lampX + 1.35f, 4.95f, lampZ),
                    new Vector3(0.55f, 0.22f, 0.42f), lampGlow, root.transform);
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

        private static GameObject CreateLocalCube(string name, Transform parent, Vector3 localPosition,
            Vector3 localScale, Material material)
        {
            var obj = GameObject.CreatePrimitive(PrimitiveType.Cube);
            obj.name = name;
            obj.transform.SetParent(parent, false);
            obj.transform.localPosition = localPosition;
            obj.transform.localScale = localScale;
            obj.GetComponent<Renderer>().sharedMaterial = material;
            Object.Destroy(obj.GetComponent<Collider>());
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