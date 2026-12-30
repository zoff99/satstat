/*
 * Copyright © 2013–2016 Michael von Glasow.
 * 
 * This file is part of LSRN Tools.
 *
 * LSRN Tools is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * LSRN Tools is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with LSRN Tools.  If not, see <http://www.gnu.org/licenses/>.
 */

package com.vonglasow.michael.satstat;

import android.Manifest;
import android.app.Application;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Handler;
import android.os.Looper;
import android.preference.PreferenceManager;
import androidx.core.app.ActivityCompat.OnRequestPermissionsResultCallback;
import androidx.core.content.ContextCompat;
import android.util.Log;

import java.util.HashSet;
import java.util.Set;

public class SatStatApplication extends Application implements OnRequestPermissionsResultCallback {

	/** The last network for which an AGPS update was considered. */
	private Network mLastNetwork = null;

	@Override
	public void onCreate()
	{
		super.onCreate();
		watchNetwork();
	}

	/**
	 * Refreshes AGPS data when a new network gets connected.
	 * <p>
	 * Android no longer tells the receiver in the manifest about network changes, so this
	 * only works while the app (or its notification service) is running.
	 */
	private void watchNetwork()
	{
		ConnectivityManager manager = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
		if (manager == null)
		{
			return;
		}
		final Handler mainThread = new Handler(Looper.getMainLooper());
		try
		{
			manager.registerDefaultNetworkCallback(new ConnectivityManager.NetworkCallback()
			{
				@Override
				public void onCapabilitiesChanged(Network network, NetworkCapabilities capabilities)
				{
					if (!capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED))
					{
						return; // no internet access (yet)
					}
					if (network.equals(mLastNetwork))
					{
						return; // only react once per connection
					}
					mLastNetwork = network;

					final String type;
					if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI))
					{
						type = Const.KEY_PREF_UPDATE_NETWORKS_WIFI;
					}
					else if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR))
					{
						type = Const.KEY_PREF_UPDATE_NETWORKS_MOBILE;
					}
					else
					{
						return;
					}
					mainThread.post(new Runnable()
					{
						@Override
						public void run()
						{
							refreshAgpsIfSelected(type);
						}
					});
				}

				@Override
				public void onLost(Network network)
				{
					mLastNetwork = null;
				}
			});
		}
		catch (RuntimeException e)
		{
			// for example if the system limit for network callbacks has been reached
			Log.w("SatStatApplication", "Cannot watch network changes: " + e.getMessage());
		}
	}

	private void refreshAgpsIfSelected(String networkType)
	{
		SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(this);
		Set<String> updateNetworks = prefs.getStringSet(Const.KEY_PREF_UPDATE_NETWORKS, new HashSet<String>());
		if (!updateNetworks.contains(networkType))
		{
			return;
		}
		// without the permission nothing can be updated, do not ask for it from the background
		if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED)
		{
			return;
		}
		GpsEventReceiver.refreshAgps(this, true, false);
	}

	@Override
	public void onRequestPermissionsResult(int requestCode, String permissions[], int[] grantResults) {
		boolean isGranted = false;
		for (int i = 0; i < grantResults.length; i++)
			if (permissions[i].equals(Manifest.permission.ACCESS_FINE_LOCATION) && (grantResults[i] == PackageManager.PERMISSION_GRANTED))
				isGranted = true;
		if (isGranted)
		{
			Intent agpsIntent = new Intent(Const.AGPS_DATA_EXPIRED);
			agpsIntent.setClass(this, GpsEventReceiver.class);
			sendBroadcast(agpsIntent);
		}
		else
		{
			Log.w("PasvLocListenerService", "ACCESS_FINE_LOCATION permission not granted. AGPS data could not be updated.");
		}
	}

}
