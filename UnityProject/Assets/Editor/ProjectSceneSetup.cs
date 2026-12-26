using UnityEditor;
using UnityEditor.SceneManagement;
using UnityEngine;
using UnityEngine.SceneManagement;
using CityTransportTycoon;

[InitializeOnLoad]
public static class ProjectSceneSetup
{
    private const string SceneFolder = "Assets/Scenes";
    private const string ScenePath = SceneFolder + "/Main.unity";

    static ProjectSceneSetup()
    {
        EditorApplication.delayCall += EnsureMainScene;
    }

    private static void EnsureMainScene()
    {
        if (EditorApplication.isPlayingOrWillChangePlaymode) return;
        if (AssetDatabase.LoadAssetAtPath<SceneAsset>(ScenePath) != null) return;

        if (!AssetDatabase.IsValidFolder(SceneFolder))
            AssetDatabase.CreateFolder("Assets", "Scenes");

        var scene = EditorSceneManager.NewScene(NewSceneSetup.EmptyScene, NewSceneMode.Single);
        var root = new GameObject("City Transport Tycoon");
        root.AddComponent<GameBootstrap>();

        EditorSceneManager.SaveScene(scene, ScenePath);
        EditorBuildSettings.scenes = new[]
        {
            new EditorBuildSettingsScene(ScenePath, true)
        };

        AssetDatabase.Refresh();
        Debug.Log("City Transport Tycoon: cena inicial criada em Assets/Scenes/Main.unity. Pressione Play para gerar a cidade.");
    }
}
