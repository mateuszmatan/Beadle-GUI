/* Based on Cloud Team templates, with slight modifications:
    Removed:
        - getAppUrl() function
    Added:
        - setEnvironmentParameters() - to apply config maps
    Modified:
        - buildImage(), deployImage() - update deployment and buildConfig even if it already exists, see: https://tools.bbh.com/confluence/display/BBHOP/Pipeline+Error - Image version mismatch Error
        - deploymentConfig replaced with deployment, see: https://tools.bbh.com/confluence/display/BBHOP/DeploymentConfig+API+is+being+deprecated+in+OpenShift+v4.14
*/

// Get info and labels from image
def inspectImage(String dockerUrl) {
    def authfile='/etc/secrets/nexus-push-secret/.dockerconfigjson'

    //Read labels from image
    def inspectText = sh (returnStdout: true, script: "set +x; skopeo inspect --authfile $authfile docker://$dockerUrl")
    return readJSON (text: inspectText)
}

// Copy or tag image using Skopeo
def copyImageFromImageStream(String internalDockerUrl, String targetDockerUrl) {

    // Docker login credentials are expected at /etc/secrets/nexus-push-secret/.dockerconfigjson. It must have login for each targeted Docker registry host:port
    def authfile='/etc/secrets/nexus-push-secret/.dockerconfigjson'
    def openshiftCertDir='/var/run/secrets/kubernetes.io/serviceaccount/'

    echo "Image $internalDockerUrl -> $targetDockerUrl"
    sh "set +x; skopeo copy -q --src-cert-dir $openshiftCertDir --src-creds openshift:\$(oc whoami -t) --authfile $authfile docker://$internalDockerUrl docker://$targetDockerUrl"
}

// Copy or tag image using Skopeo
def copyImage(String sourceDockerUrl, String targetDockerUrl) {
    // Docker login credentials are expected at /etc/secrets/nexus-push-secret/.dockerconfigjson. It must have login for each targeted Docker registry host:port
    def authfile='/etc/secrets/nexus-push-secret/.dockerconfigjson'

    echo "Image $sourceDockerUrl -> $targetDockerUrl"
    sh "set +x; skopeo copy -q --authfile $authfile docker://$sourceDockerUrl docker://$targetDockerUrl"
}

// Technically global valiables are accessible, but it's better to pass them as parameters
def buildImage(String appName, String appVersion, openshift) {

    //Build tag
    def now = new Date()
    def nowFormat = now.format("yyyyMMdd-HHmmss", TimeZone.getTimeZone('UTC'))
    buildTag= "$appVersion-$nowFormat"

    def bcExists = openshift.selector("bc", appName).exists()
    echo "${bcExists ? 'Updating' : 'Creating'} build config $appName"
    def models = openshift.process( readFile('bc.yaml') , "-p" , "APP_NAME=$appName")
    echo "${bcExists ? 'Updated' : 'Created'}: ${openshift.apply( models ).names()}"

    //Add label to image
    sh "echo >>Dockerfile"
    sh "echo LABEL com.bbh.app.name=$appName >>Dockerfile"
    sh "echo LABEL com.bbh.app.version=$appVersion >>Dockerfile"
    sh "echo LABEL com.bbh.image.build=$buildTag >>Dockerfile"

    //Start build
    def buildConfig=openshift.selector("bc",appName)
    build = buildConfig.startBuild("--from-dir=.")
    // Wait and watch logs
    build.logs("-f")

    // Check status
    isBuildRunning = true
    while(isBuildRunning) {
        status = build.object().status
        statusPhase = status.phase.toLowerCase()
        if(statusPhase == "complete") {
            echo "Build completed successfully."
            isBuildRunning = false
        } else if(statusPhase == "error" || statusPhase == "failed") {
            echo "Build failed."
            isBuildRunning = false
        } else {
            echo "Status is ${statusPhase}"
            sleep(3)
        }
    }

    // Read the internal docker url - output of the build
    def imageStreamTagName = status.outputDockerImageReference
    def sha256Id = status.output.to.imageDigest
    def internalDockerUrl = imageStreamTagName.replaceAll(':[^:]*$',"@$sha256Id")
    echo "Build output ImageStream: $imageStreamTagName = $internalDockerUrl"

    return [internalDockerUrl, buildTag, sha256Id]
}

//Update ConfigMap from git
def setEnvironmentParameters(String appName, String env, openshift) {

    configMapPath="openshift/$env/$appName-config.yaml"

    echo "Config map to apply $configMapPath"
    echo readFile(configMapPath)

    if (openshift.selector("configmap",appName).exists()) {
        echo "Replacing config map"
        openshift.raw("replace -f $configMapPath")
    } else {
        echo "Creating config map"
        openshift.raw("create -f $configMapPath")
    }
}

// Deploy image in a project
def deployImage(
        String appName,
        String dockerRepo,
        String buildTag,
        String dockerSha256Id,
        String overlayDir,
        openshift
) {
    def deploymentExists = openshift.selector("deployment", appName).exists()
    echo "${deploymentExists ? 'Updating' : 'Creating'} deployment $appName"

    openshift.raw('apply', '-k', overlayDir)

    echo "Set image on image stream: $dockerRepo:$buildTag"
    openshift.tag("$dockerRepo:$buildTag", "$appName:latest", "--reference-policy=local")
    openshift.raw("label", "deployment", "$appName", "--overwrite=true", "tag=$buildTag")

    def isUpdatingImageStream = true
    def waitTime = 30
    def syncCounter = 1
    def maxCounter = 8
    while (isUpdatingImageStream && syncCounter <= maxCounter) {
        echo "[WAITING] Waiting for image stream to update. Loop counter: ${syncCounter} / ${maxCounter}"

        def istag = openshift.selector('istag', "$appName:latest")
        def istagExists = istag.exists()

        if (istagExists) {
            def currentSha = istag.object().image?.metadata?.name
            if (currentSha == dockerSha256Id) {
                echo "[SUCCESS] Image stream updated successfully. istag $appName:latest set to $currentSha"
                isUpdatingImageStream = false
            } else {
                echo "[WAITING] istag exists but sha doesn't match. current: $currentSha != expected: $dockerSha256Id"
                sleep(waitTime)
                syncCounter++
            }
        } else {
            echo "[WAITING] istag doesn't exist yet"
            sleep(waitTime)
            syncCounter++
        }
    }

    if (isUpdatingImageStream) {
        echo "[WARNING] Image stream NOT in sync yet. Verify application version after deployment."
    }

    echo "Rollout deployment and wait"
    openshift.raw("rollout", "restart", "deployment/$appName")
    openshift.selector("deployment", appName).rollout().status()
}

def isMasterReleaseOrDevelopBranch(String branchName) {
    return branchName ==~ /^(master|release\/.+|develop)$/
}

return this