package git.artdeell.mojo.authenticator.accounts;


import android.graphics.BitmapFactory;
import android.util.Log;

import git.artdeell.mojo.Tools;
import git.artdeell.mojo.authenticator.AuthType;
import git.artdeell.mojo.utils.FileUtils;
import git.artdeell.mojo.utils.JSONUtils;

import java.io.*;
import java.net.URL;

import android.graphics.Bitmap;

import androidx.annotation.Keep;

import com.google.gson.JsonParseException;

import org.apache.commons.io.IOUtils;

@Keep
public class Account {
    protected transient File mSaveLocation;
    public String accessToken = "0"; // access token
    public String profileId = "00000000-0000-0000-0000-000000000000"; // profile UUID, for obtaining skin
    public String username = "Steve";
    public AuthType authType = AuthType.LOCAL;
    public boolean isMicrosoft = false;
    public String refreshToken = "0";
    public String xuid;
    public long expiresAt;
    private transient Bitmap mFaceCache;

    protected Account() {}

    public void updateSkinFace() {
        String skinFaceUrlTemplate = authType.skinUrl;
        if(skinFaceUrlTemplate == null) return;
        String skinFaceUrl = String.format(skinFaceUrlTemplate, username);
        try {
            Log.i("SkinLoader", "Updating skin face...");
            File skinFile = getSkinFaceFile();
            // Streaming it directly breaks on some devices
            byte[] skinBytes = IOUtils.toByteArray(new URL(skinFaceUrl));
            Bitmap skinBitmap = BitmapFactory.decodeByteArray(skinBytes, 0, skinBytes.length);
            if(skinBitmap == null) return;
            Bitmap skinFace = new SkinHeadRenderer().render(100, skinBitmap);
            skinBitmap.recycle();
            if(skinFace == null) return;
            try(FileOutputStream fileOutputStream = new FileOutputStream(skinFile)) {
                skinFace.compress(Bitmap.CompressFormat.WEBP, 90, fileOutputStream);
            }
            Log.i("SkinLoader", "Update skin face success");
        } catch (IOException e) {
            // Skin refresh limit, no internet connection, etc...
            // Simply ignore updating skin face
            Log.w("SkinLoader", "Could not update skin face", e);
        }
    }

    public boolean isLocal(){
        return accessToken.equals("0");
    }

    public Account toLocal() {
        Account localAccount = new Account();
        localAccount.username = this.username;
        localAccount.authType = AuthType.LOCAL;
        return localAccount;
    }

    public void save() throws IOException {
        if(mSaveLocation == null) throw new RuntimeException("Not supposed to save ephemeral account");
        FileUtils.ensureParentDirectory(mSaveLocation);
        JSONUtils.writeToFile(mSaveLocation, this);
    }

    public Account reload() {
        try {
            Account account = JSONUtils.readFromFile(mSaveLocation, Account.class);
            if(account == null) return null;
            account.mSaveLocation = mSaveLocation;
            return account;
        }catch (IOException | JsonParseException e) {
            return null;
        }
     }

    /**
     * Retorna primeiro uma face personalizada escolhida no launcher; se não houver,
     * retorna a face obtida do serviço da conta online.
     */
    public synchronized Bitmap getSkinFace(){
        File customFace = getCustomSkinFaceFile();
        File skinFaceFile = customFace.exists() ? customFace : (isLocal() ? null : getSkinFaceFile());
        if (skinFaceFile == null || !skinFaceFile.exists()) return null;
        if (mFaceCache == null || mFaceCache.isRecycled()) {
            mFaceCache = BitmapFactory.decodeFile(skinFaceFile.getAbsolutePath());
        }
        return mFaceCache;
    }

    /** Salva uma prévia 3D da skin escolhida pelo usuário, sem alterar a conta online. */
    public synchronized void setCustomSkinFace(Bitmap face) throws IOException {
        if (face == null || face.isRecycled()) throw new IOException("Imagem de skin inválida");
        File file = getCustomSkinFaceFile();
        FileUtils.ensureParentDirectory(file);
        try (FileOutputStream output = new FileOutputStream(file)) {
            if (!face.compress(Bitmap.CompressFormat.WEBP, 92, output)) {
                throw new IOException("Não foi possível salvar a prévia da skin");
            }
            output.flush();
        }
        clearFaceCache();
    }

    /** Remove somente a prévia personalizada; não altera a skin no servidor da conta. */
    public synchronized void clearCustomSkinFace() {
        File file = getCustomSkinFaceFile();
        if (file.exists()) {
            // A falha ao remover é tratada mantendo o cache antigo em vez de quebrar o perfil.
            if (!file.delete()) Log.w("SkinLoader", "Could not remove custom skin face");
        }
        clearFaceCache();
    }

    private void clearFaceCache() {
        // ImageViews podem continuar referenciando o bitmap até o próximo frame.
        // Apenas soltamos a referência do Account e deixamos o GC liberar a imagem.
        mFaceCache = null;
    }

    private File getCustomSkinFaceFile() {
        return new File(Tools.DIR_CACHE, "skin-custom-face-" + profileId + "-" + authType.name() + ".webp");
    }

    private File getSkinFaceFile() {
        return new File(Tools.DIR_CACHE, "skin-face-" + profileId + "-" + authType.name() + ".webp");
    }
}
