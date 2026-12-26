using UnityEngine;

namespace CityTransportTycoon
{
    public sealed class GameBootstrap : MonoBehaviour
    {
        [RuntimeInitializeOnLoadMethod(RuntimeInitializeLoadType.AfterSceneLoad)]
        private static void CreateAutomatically()
        {
            if (FindAnyObjectByType<GameBootstrap>() != null) return;
            var game = new GameObject("City Transport Tycoon");
            game.AddComponent<GameBootstrap>();
        }

        [SerializeField] private bool generateDemoCity = true;
        [SerializeField] private int citySeed = 8241;

        private void Start()
        {
            Application.targetFrameRate = 60;
            QualitySettings.vSyncCount = 1;
            ConfigureLighting();

            if (generateDemoCity)
                ProceduralCityGenerator.Generate(transform, citySeed);

            // Build the navigable graph used by future stop placement and bus route tools.
            var roadNetwork = gameObject.AddComponent<RoadNetwork>();
            roadNetwork.BuildDemoNetwork();

            var busStopManager = gameObject.AddComponent<BusStopManager>();
            busStopManager.Initialize(roadNetwork);

            var busRouteManager = gameObject.AddComponent<BusRouteManager>();
            busRouteManager.Initialize(roadNetwork, busStopManager);

            var busFleetManager = gameObject.AddComponent<BusFleetManager>();
            busFleetManager.Initialize(busRouteManager, busStopManager);

            var cameraController = CreateCamera();
            var gameFlow = gameObject.AddComponent<GameFlowController>();
            gameFlow.Initialize(cameraController);
        }

        private static void ConfigureLighting()
        {
            RenderSettings.ambientMode = UnityEngine.Rendering.AmbientMode.Trilight;
            RenderSettings.ambientSkyColor = new Color(0.48f, 0.58f, 0.72f);
            RenderSettings.ambientEquatorColor = new Color(0.36f, 0.39f, 0.34f);
            RenderSettings.ambientGroundColor = new Color(0.19f, 0.18f, 0.16f);
            RenderSettings.fog = true;
            RenderSettings.fogColor = new Color(0.68f, 0.74f, 0.80f);
            RenderSettings.fogMode = FogMode.ExponentialSquared;
            RenderSettings.fogDensity = 0.0012f;

            var sunObject = new GameObject("Sun - Directional Light");
            var sun = sunObject.AddComponent<Light>();
            sun.type = LightType.Directional;
            sun.intensity = 1.35f;
            sun.color = new Color(1f, 0.91f, 0.78f);
            sun.shadows = LightShadows.Soft;
            sun.shadowStrength = 0.78f;
            sunObject.transform.rotation = Quaternion.Euler(48f, -32f, 0f);
        }

        private static OrbitCameraController CreateCamera()
        {
            var cameraObject = new GameObject("Main Camera");
            cameraObject.tag = "MainCamera";
            var camera = cameraObject.AddComponent<Camera>();
            camera.fieldOfView = 48f;
            camera.nearClipPlane = 0.1f;
            camera.farClipPlane = 1800f;
            cameraObject.AddComponent<AudioListener>();
            var controller = cameraObject.AddComponent<OrbitCameraController>();
            controller.SetTarget(new Vector3(0f, 0f, 0f));
            return controller;
        }
    }
}
