/*
 * This file is part of SatStat.
 *
 * SatStat is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * SatStat is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with SatStat.  If not, see <http://www.gnu.org/licenses/>.
 */

package com.vonglasow.michael.satstat.utils;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.content.ContextCompat;

import com.vonglasow.michael.satstat.Const;

import java.io.File;

/**
 * Answers one question for the whole app: may we use the storage for offline maps?
 *
 * Android 11 (API 30) and later never grant WRITE_EXTERNAL_STORAGE to an app
 * that targets a recent Android version, so asking for it is pointless there.
 * On those versions the app only uses its own folder, which needs no permission.
 */
public class StorageAccess
{
    private StorageAccess()
    {
        // only static helper methods, nobody needs an instance
    }


    /**
     * Tells whether offline maps can use the storage right now.
     *
     * @param context any valid context, may be null
     * @return true if storage can be used, false if the permission is still missing
     */
    public static boolean isStorageAccessGranted(Context context)
    {
        if (context == null)
        {
            return false;
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R)
        {
            // no permission needed (or available) on Android 11 and later
            return true;
        }

        int result = ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE);
        return (result == PackageManager.PERMISSION_GRANTED);
    }


    /**
     * Gives the folder in which offline maps are looked for when the user has not picked one.
     *
     * On Android 11 and later this is a folder owned by the app, because the old
     * default (shared storage) can no longer be read or written there.
     * If that folder is not available, the old default is returned instead.
     *
     * @param context any valid context, may be null
     * @return the absolute path of the folder, never null
     */
    public static String getDefaultMapPath(Context context)
    {
        if ((context == null) || (Build.VERSION.SDK_INT < Build.VERSION_CODES.R))
        {
            return Const.MAP_PATH_DEFAULT;
        }

        File appFolder = context.getExternalFilesDir(null);
        if (appFolder == null)
        {
            // storage is not mounted right now
            return Const.MAP_PATH_DEFAULT;
        }

        File mapFolder = new File(appFolder, "maps");
        // create it if needed, a failure is fine because every user of the path checks it
        mapFolder.mkdirs();
        return mapFolder.getAbsolutePath();
    }
}
