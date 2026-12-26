using UnityEngine;

namespace CityTransportTycoon
{
    public sealed class OrbitCameraController : MonoBehaviour
    {
        [SerializeField] private float distance = 105f;
        [SerializeField] private float minDistance = 18f;
        [SerializeField] private float maxDistance = 320f;
        [SerializeField] private float orbitSpeed = 4f;
        [SerializeField] private float panSpeed = 0.8f;
        [SerializeField] private float zoomSpeed = 18f;

        private Vector3 target;
        private float yaw = 45f;
        private float pitch = 35.264f;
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
            if (Input.GetMouseButton(1))
            {
                yaw += Input.GetAxis("Mouse X") * orbitSpeed;
                pitch -= Input.GetAxis("Mouse Y") * orbitSpeed;
                pitch = Mathf.Clamp(pitch, 18f, 78f);
            }

            if (Input.GetMouseButton(2))
            {
                var right = transform.right;
                var forward = Vector3.Cross(right, Vector3.up).normalized;
                target += (-right * Input.GetAxis("Mouse X") - forward * Input.GetAxis("Mouse Y")) * panSpeed * distance * 0.025f;
            }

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
