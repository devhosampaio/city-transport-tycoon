using UnityEngine;

namespace CityTransportTycoon
{
    public sealed class OrbitCameraController : MonoBehaviour
    {
        [SerializeField] private float distance = 105f;
        [SerializeField] private float minDistance = 18f;
        [SerializeField] private float maxDistance = 320f;
        [SerializeField] private float moveSpeed = 42f;
        [SerializeField] private float zoomSpeed = 18f;
        [SerializeField] private float pitch = 35.264f;

        private Vector3 target;
        private float yaw = 45f;
        private Camera controlledCamera;

        private void Awake()
        {
            controlledCamera = GetComponent<Camera>();
            if (controlledCamera != null)
                controlledCamera.orthographic = true;
        }

        public void SetTarget(Vector3 value)
        {
            target = value;
            UpdatePosition();
        }

        private void LateUpdate()
        {
            // WASD moves across the ground plane relative to the current camera direction.
            Vector3 forward = Quaternion.Euler(0f, yaw, 0f) * Vector3.forward;
            Vector3 right = Quaternion.Euler(0f, yaw, 0f) * Vector3.right;
            Vector3 movement = Vector3.zero;

            if (Input.GetKey(KeyCode.W)) movement += forward;
            if (Input.GetKey(KeyCode.S)) movement -= forward;
            if (Input.GetKey(KeyCode.D)) movement += right;
            if (Input.GetKey(KeyCode.A)) movement -= right;

            if (movement.sqrMagnitude > 0.001f)
            {
                float zoomFactor = Mathf.Clamp(distance / 105f, 0.35f, 2.5f);
                target += movement.normalized * moveSpeed * zoomFactor * Time.deltaTime;
            }

            // Rotate in fixed quarter-turns; free mouse orbit is intentionally disabled.
            if (Input.GetKeyDown(KeyCode.E)) yaw += 90f;
            if (Input.GetKeyDown(KeyCode.Q)) yaw -= 90f;
            yaw = Mathf.Repeat(yaw, 360f);

            float scroll = Input.mouseScrollDelta.y;
            if (Mathf.Abs(scroll) > 0.001f)
                distance = Mathf.Clamp(distance - scroll * zoomSpeed, minDistance, maxDistance);

            if (controlledCamera != null && controlledCamera.orthographic)
                controlledCamera.orthographicSize = Mathf.Clamp(distance * 0.42f, 8f, 135f);

            UpdatePosition();
        }

        private void UpdatePosition()
        {
            var rotation = Quaternion.Euler(pitch, yaw, 0f);
            transform.position = target + rotation * new Vector3(0f, 0f, -distance);
            transform.rotation = rotation;
        }
    }
}
