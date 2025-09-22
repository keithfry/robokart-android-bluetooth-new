package com.frybynite.robokart;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;

import android.bluetooth.BluetoothGatt;
import android.bluetooth.BluetoothGattCharacteristic;
import android.util.Log;

public class DataTransferRunnable implements Runnable {
	
	protected static final String TAG = DataTransferRunnable.class.getSimpleName();
	
		
	boolean kill = false;

	public synchronized void kill() {
		kill = true;
	}

    RoboKartApplication app;
    BluetoothGattCharacteristic leftRightChar;
    BluetoothGattCharacteristic speedChar;
	BluetoothGattCharacteristic lrsChar;
    BluetoothGatt gatt;

	public DataTransferRunnable(RoboKartApplication app, BluetoothGatt gatt, BluetoothGattCharacteristic leftRightChar,
								BluetoothGattCharacteristic speedChar, BluetoothGattCharacteristic lrsChar) {
        this.app = app;
        this.leftRightChar = leftRightChar;
        this.speedChar = speedChar;
		this.lrsChar = lrsChar;
        this.gatt = gatt;
	}

	
	long lastPingTime =0;
	final long MAX_PING_TS = 3000;
	
	protected boolean tooLongWithoutPing() {
		long curr = System.currentTimeMillis();
		return (curr-lastPingTime) > MAX_PING_TS;
	}
	@Override
	public void run() {

		
		while (!kill) {
            writeData();
			quickPause();
		}
		
		cleanUp();
	}


    boolean receivePing() {
		boolean pinged = false;

		return pinged;
	}
	
	void closeConnection() {
		Log.d(TAG, "closeConnection()");
		
	}
	
	private short speed;
	private short leftRight;
	private short soundCode;
	
	public void updateSpeedDirection(short speed, short leftRight) {
		this.speed = speed;
		this.leftRight = leftRight;
	}
	
	public void playSound(short soundCode) {
		this.soundCode = soundCode;
	}

	protected void writeData2() {
		leftRightChar.setValue(shortBytes(leftRight));
		gatt.writeCharacteristic(leftRightChar);
		speedChar.setValue(shortBytes(speed));
		gatt.writeCharacteristic(speedChar);
	}

	protected void writeData() {
		lrsChar.setValue(longBytes(leftRight, speed));
		gatt.writeCharacteristic(lrsChar);
	}

    boolean flipFlop = true;
    // apparently only one characteristic can be writtent at a time? dunno about that,
    // but flip flopping anyway.
	protected void writeDataOrig() {
        flipFlop = !flipFlop;
        if (flipFlop) {
            leftRightChar.setValue(shortBytes(leftRight));
            gatt.writeCharacteristic(leftRightChar);
        }
        else {
            speedChar.setValue(shortBytes(speed));
            gatt.writeCharacteristic(speedChar);
        }
	}

    static byte[] _shortBytes = new byte[2];
    private byte[] shortBytes(short x) {
        _shortBytes[0] = (byte)(x & 0xff);
        _shortBytes[1] = (byte)((x >> 8) & 0xff);
        return _shortBytes;
    }

	static byte[] _longBytes = new byte[4];
	private byte[] longBytes(short low, short high) {
		_longBytes[0] = (byte)(low & 0xff);
		_longBytes[1] = (byte)((low >> 8) & 0xff);
		_longBytes[2] = (byte)(high & 0xff);
		_longBytes[3] = (byte)((high >> 8) & 0xff);
		return _longBytes;
	}


	protected void quickPause() {
		try {
			Thread.sleep(100);
		} catch (InterruptedException e) {
		}
	}
	protected void cleanUp() {
		Log.d(TAG, "cleanUp()");

		// TODO

	}

}
