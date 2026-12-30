package com.coelhotechne.detection_system_home_api.cluster.config;

import com.coelhotechne.detection_system_home_api.cluster.domain.enums.CloudProvider;
import com.coelhotechne.detection_system_home_api.cluster.domain.enums.ClusterRuntime;
import org.apache.catalina.Cluster;

import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;

public record CloudEnvironment(
        CloudProvider provider,
        ClusterRuntime runtime,
        String region,
        String zone,
        String instanceId,
        String namespace
) {
    public static final CloudEnvironment UNKNOWN =
            new CloudEnvironment(CloudProvider.UNKNOWN, ClusterRuntime.HOST, null, null, null, null);
    public static  CloudEnvironment detect(ClusterProperties.Cloud config, Map<String,String>env, boolean dockerEnvFile){
        Objects.requireNonNull(env,"env is required");
        ClusterProperties.Cloud cfg = config != null ? config : new ClusterProperties.Cloud(null, null, null, null, null);
        if (!cfg.isAutoDetect()){
            return new CloudEnvironment(parseProvider(cfg.provider()),
                    ClusterRuntime.HOST,
                    cfg.region(),
                    cfg.zone(),
                    cfg.instanceId(),
                    null);
        }
        ClusterRuntime runtime = runtime(env, dockerEnvFile);
        CloudProvider provider = cfg.provider() != null ? parseProvider(cfg.provider()) : provider(env, runtime);

        String region = first(cfg.region(), env.get("CLOUD_REGION"), env.get("AWS_REGION"), env.get("AWS_DEFAULT_REGION"),
                env.get("GOOGLE_CLOUD_REGION"), env.get("REGION_NAME"), env.get("OCI_RESOURCE_PRINCIPAL_REGION"));

        String zone = first(cfg.zone(), env.get("CLOUD_ZONE"), env.get("AVAILABILITY_ZONE"));

        String instance = first(cfg.instanceId(), env.get("POD_NAME"), env.get("CONTAINER_APP_REPLICA_NAME"),
                env.get("WEBSITE_INSTANCE_ID"), env.get("K_REVISION"),
                runtime == ClusterRuntime.HOST ? null : env.get("HOSTNAME"));

        String namespace = runtime == ClusterRuntime.KUBERNETES ? first(env.get("POD_NAMESPACE")) : null;

        return new CloudEnvironment(provider, runtime, clip(region, 64), clip(zone, 64), clip(instance, 128), clip(namespace, 63));
    }
    static ClusterRuntime runtime(Map<String,String>env,boolean dockerEnvFile){
        if (has(env, "KUBERNETES_SERVICE_HOST")) return ClusterRuntime.KUBERNETES;
        if (has(env, "ECS_CONTAINER_METADATA_URI_V4") || has(env, "ECS_CONTAINER_METADATA_URI")) return ClusterRuntime.AWS_ECS;
        if (has(env, "K_SERVICE")) return ClusterRuntime.GCP_CLOUD_RUN;
        if (has(env, "CONTAINER_APP_NAME")) return ClusterRuntime.AZURE_CONTAINER_APPS;
        if (has(env, "WEBSITE_SITE_NAME")) return ClusterRuntime.AZURE_APP_SERVICE;
        return dockerEnvFile ? ClusterRuntime.DOCKER : ClusterRuntime.HOST;
    }

    static CloudProvider provider(Map<String,String>env,ClusterRuntime runtime){
        if (runtime == ClusterRuntime.AWS_ECS || has(env, "AWS_REGION") || has(env, "AWS_DEFAULT_REGION")
                || has(env, "AWS_EXECUTION_ENV")){
            return CloudProvider.AWS;
        }if (runtime == ClusterRuntime.GCP_CLOUD_RUN || has(env, "GOOGLE_CLOUD_PROJECT") || has(env, "GCP_PROJECT")
                || has(env, "GOOGLE_CLOUD_REGION")) return CloudProvider.GCP;
        if (runtime == ClusterRuntime.AZURE_APP_SERVICE || runtime == ClusterRuntime.AZURE_CONTAINER_APPS)
            return CloudProvider.AZURE;
        if (has(env, "OCI_RESOURCE_PRINCIPAL_VERSION") || has(env, "OCI_RESOURCE_PRINCIPAL_REGION")) return CloudProvider.OCI;
        return CloudProvider.UNKNOWN;
    }

    static CloudProvider parseProvider(String value){
        if (value == null || value.isBlank()){
            return CloudProvider.UNKNOWN;
        }
        String v = value.trim().toUpperCase(Locale.ROOT).replace('-','_');
        return switch (v){
            case "AMAZON", "AMAZON_WEB_SERVICES" -> CloudProvider.AWS;
            case "GOOGLE", "GOOGLE_CLOUD", "GCE", "GKE" -> CloudProvider.GCP;
            case "MICROSOFT", "MICROSOFT_AZURE" -> CloudProvider.AZURE;
            case "ORACLE", "ORACLE_CLOUD" -> CloudProvider.OCI;
            case "LOCAL", "ONPREM", "ON_PREM", "ON_PREMISE" -> CloudProvider.ON_PREMISES;
            default -> {
                try {
                    yield CloudProvider.valueOf(v);
                } catch (IllegalArgumentException ex) {
                    yield CloudProvider.OTHER;
                }
            }
        };
    }

    private static boolean has(Map<String, String>env, String name){
        String v = env.get(name);
        return v != null && !v.isBlank();
    }
    private static String first(String... values){
        return Stream.of(values).filter(v -> v != null && !v.isBlank()).map(String::trim).findFirst().orElse(null);
    }
    private static String clip(String value, int max){
        return value == null || value.length() <= max ? value : value.substring(0,max);
    }
}
