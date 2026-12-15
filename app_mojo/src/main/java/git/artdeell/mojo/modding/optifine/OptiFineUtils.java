package git.artdeell.mojo.modding.optifine;

import git.artdeell.mojo.Tools;
import git.artdeell.mojo.instances.InstanceInstaller;
import git.artdeell.mojo.utils.DownloadUtils;

import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Objects;

public class OptiFineUtils {

    public static OptiFineVersions downloadOptiFineVersions() throws IOException {
        try {
            return DownloadUtils.downloadStringCached("https://optifine.net/downloads",
                    "of_downloads_page", new OptiFineScraper());
        }catch (DownloadUtils.ParseException e) {
            e.printStackTrace();
            return null;
        }
    }

    public static InstanceInstaller createInstaller(OptiFineVersion version) throws IOException {
        int installerHash = Objects.hash(version.versionName, version.gameVersion);
        File installerLocation = new File(Tools.DIR_CACHE, "optifine-installer-"+installerHash+".jar");
        File agentJar = new File(Tools.DIR_DATA, "forge_installer/forge_installer.jar");
        if (!agentJar.exists()) {
            throw new IOException("forge_installer agent jar is missing at " + agentJar.getAbsolutePath()
                    + " — reinstall Nexus so bundled components are extracted");
        }
        InstanceInstaller instanceInstaller = new InstanceInstaller();
        instanceInstaller.installerUrlTransformer = "optifine";
        instanceInstaller.installerDownloadUrl = version.downloadUrl;
        instanceInstaller.installerJar = installerLocation.getAbsolutePath();
        instanceInstaller.commandLineArgs = java.util.Collections.singletonList("-javaagent:"+agentJar.getAbsolutePath()+"=OF");
        return instanceInstaller;
    }

    public static class OptiFineVersions {
        public List<String> gameVersions;
        public List<List<OptiFineVersion>> optifineVersions;
    }
    public static class OptiFineVersion {
        public String gameVersion;
        public String versionName;
        public String downloadUrl;
    }
}
