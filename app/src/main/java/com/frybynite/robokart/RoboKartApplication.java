package com.frybynite.robokart;

import android.app.Application;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothGatt;
import android.bluetooth.BluetoothGattCharacteristic;
import android.bluetooth.BluetoothManager;
import android.content.Context;
import android.util.Log;

public class RoboKartApplication extends Application {

	protected static final String TAG = RoboKartApplication.class.getSimpleName();
	
	public static final int PORT = 9000;
	
	DataTransferRunnable dtRunnable;
	Thread dtThread;
	
	
	/**
	 * Set the speed and direction of the kart.
	 * 
	 * @param speed betwee 0 and Short.MAX_VALUE
	 * @param leftRight between Short.MIN_VALUE and Short.MAX_VALUE
	 */
	public void updateSpeedDirection(short speed, short leftRight) {
		if (dtRunnable != null) dtRunnable.updateSpeedDirection(speed, leftRight);
	}
	
	/**
	 * Play an indexed sound. 
	 * 
	 * @param soundCode The number of the sound to play.
	 */
	public void playSound(short soundCode) {
		dtRunnable.playSound(soundCode);
	}
	



	public void startServiceThread(BluetoothGatt gatt, BluetoothGattCharacteristic leftRightChar, BluetoothGattCharacteristic speedChar,
								   BluetoothGattCharacteristic lrsChar) {
		dtRunnable = new DataTransferRunnable(this, gatt, leftRightChar, speedChar, lrsChar);
		dtThread = new Thread(dtRunnable);
		dtThread.start();
	}
	
	public void stopServiceThread() {
		if (dtThread != null && dtThread.isAlive()) {
			dtRunnable.kill();
			try {
				dtThread.join();
			} catch (InterruptedException e) {
				Log.e(TAG, "Error joining thread", e);
			}
		}
	}
	
	@Override
	public void onTerminate() {
		stopServiceThread();
	}
	
	
}
