package com.frybynite.robokart;

import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import android.app.Activity;
import android.app.AlertDialog;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothGatt;
import android.bluetooth.BluetoothGattCallback;
import android.bluetooth.BluetoothGattCharacteristic;
import android.bluetooth.BluetoothGattService;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothProfile;
import android.bluetooth.le.BluetoothLeScanner;
import android.bluetooth.le.ScanCallback;
import android.bluetooth.le.ScanFilter;
import android.bluetooth.le.ScanResult;
import android.bluetooth.le.ScanSettings;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.util.Log;
import android.view.WindowManager;
import android.widget.TextView;
import android.Manifest;

import com.frybynite.robokart.util.SystemUiHider;

/**
 * An example full-screen activity that shows and hides the system UI (i.e.
 * status bar and navigation/system bar) with user interaction.
 *
 * @see SystemUiHider
 */
public class MainActivity extends Activity implements SensorEventListener {
	
	protected static final String TAG = MainActivity.class.getSimpleName();

	TextView ipAddress;
	TextView yValueTextView;
	TextView xValueTextView;
	TextView rValueTextView;
	TextView aValueTextView;
	TextView statusView;
	VerticalSeekBar acceleratorBar;
	
	private SensorManager mSensorManager; 
	private Sensor mAccelerometer; 
	//private final float NOISE = 2.0f;
	
	DynamicUpdateRunnable dynamicUpdateRunnable;
	
	protected class DynamicUpdateRunnable implements Runnable {
		protected boolean kill = false;

		public void kill() {
			kill = true;
		}
		@Override
		public void run() {
			while (!kill) {
				try {
					Thread.sleep(100);
				} catch (InterruptedException e) {
				}
				if (!kill) {
					runOnUiThread(new Runnable() {

					@Override
					public void run() {
						updateStatus();
					}
					});
				}
			}
		}
	};
    private ConnectionStatus status = ConnectionStatus.ACCEPTING_CONNECTION;

    protected void updateStatus() {
		int color = Color.GRAY;
		int textColor = Color.BLACK;
		String msg = "Unknown";
		if (ConnectionStatus.ACCEPTING_CONNECTION == status) {
			color = Color.WHITE;
			msg = "Waiting";
		}
		else if (ConnectionStatus.CONNECTED_OK == status) {
			color = Color.GREEN;
			msg = "OK";
			textColor = Color.WHITE;
		}
		else if (ConnectionStatus.DISCONNECTED == status) {
			color = Color.RED;
			msg = "Disconnected";
			textColor = Color.WHITE;
		}
		else if (ConnectionStatus.DISCOVERING == status) {
			color = Color.BLUE;
			msg = "Discovering";
			textColor = Color.WHITE;
		}
		statusView.setBackgroundColor(color);
		statusView.setTextColor(textColor);
		statusView.setText(msg);
	}

    public BluetoothManager bluetoothManager;
    public BluetoothAdapter bluetoothAdapter;
    private BluetoothLeScanner mLEScanner;
    private ScanSettings settings;
    private ArrayList<ScanFilter> filters;
    private BluetoothGatt mGatt;
    private static final long SCAN_PERIOD = 10000;
    private DataTransferRunnable dataTransferRunnable;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_main);
        if (getActionBar() != null) getActionBar().hide();


        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        
        ipAddress = (TextView) findViewById(R.id.ipTextView);
        xValueTextView = (TextView)findViewById(R.id.xValueTextView);
        yValueTextView = (TextView)findViewById(R.id.yValueTextView);
        rValueTextView = (TextView)findViewById(R.id.rValueTextView);
        aValueTextView = (TextView)findViewById(R.id.aValueTextView);
        statusView     = (TextView)findViewById(R.id.statusView);
        acceleratorBar = (VerticalSeekBar)findViewById(R.id.acceleratorBar);
        
        mSensorManager = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        mAccelerometer = mSensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);

        bluetoothManager = (BluetoothManager) getSystemService(Context.BLUETOOTH_SERVICE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            // Android M Permission check
            if (this.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                final AlertDialog.Builder builder = new AlertDialog.Builder(this);
                builder.setTitle("This app needs location access");
                builder.setMessage("Please grant location access so this app can detect beacons.");
                builder.setPositiveButton(android.R.string.ok, null);
                builder.setOnDismissListener(new DialogInterface.OnDismissListener() {
                    public void onDismiss(DialogInterface dialog) {
                        requestPermissions(new String[]{Manifest.permission.ACCESS_COARSE_LOCATION}, PERMISSION_REQUEST_COARSE_LOCATION);
                    }
                });
                builder.show();
            } else {
                bluetoothAdapter = bluetoothManager.getAdapter();
            }
        } else {
            bluetoothAdapter = bluetoothManager.getAdapter();
            ipAddress.setText(Utils.getIPAddress(true));
        }
    }
    
    

    static DecimalFormat ACCEL_FORMAT = new DecimalFormat("00.000");

	protected RoboKartApplication app() {
		return (RoboKartApplication)getApplication();
	}

	private static final int PERMISSION_REQUEST_COARSE_LOCATION = 1;
	private static final int PERMISSION_REQUEST_CALL_PHONE = 1;

	@Override
    public void onResume() {
    	super.onResume();

        // Make sure we can connect to bluetooth.
        if (bluetoothAdapter == null || !bluetoothAdapter.isEnabled()) {
//            Intent enableBtIntent = new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE);
//            startActivityForResult(enableBtIntent, REQUEST_ENABLE_BT);
        } else {
            if (Build.VERSION.SDK_INT >= 21) {
                mLEScanner = bluetoothAdapter.getBluetoothLeScanner();
                settings = new ScanSettings.Builder()
                        .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
                        .build();
                filters = new ArrayList<ScanFilter>();
            }
            scanLeDevice(true);
        }

    	mSensorManager.registerListener(this, mAccelerometer, SensorManager.SENSOR_DELAY_GAME);
    	
    	dynamicUpdateRunnable = new DynamicUpdateRunnable();
    	(new Thread(dynamicUpdateRunnable)).start();
    }
    
    @Override
    public void onPause() {
    	super.onPause();

        if (bluetoothAdapter != null && bluetoothAdapter.isEnabled()) {
            scanLeDevice(false);
        }

        mSensorManager.unregisterListener(this);
    	dynamicUpdateRunnable.kill();
    	dynamicUpdateRunnable = null;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (mGatt == null) {
            return;
        }
        mGatt.close();
        mGatt = null;
    }

    private int REQUEST_ENABLE_BT = 1;

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == REQUEST_ENABLE_BT) {
            if (resultCode == Activity.RESULT_CANCELED) {
                //Bluetooth not enabled.
                finish();
                return;
            }
        }
        super.onActivityResult(requestCode, resultCode, data);
    }

    protected short leftRight = (short)0;
    protected short speed = (short)0;
    

	@Override
	public void onAccuracyChanged(Sensor sensor, int accuracy) {
		// do I care?
	}

	RoboKartApplication getRKApp() {
		return (RoboKartApplication)getApplication();
	}
    Handler mHandler = new Handler();

    private void scanLeDevice(final boolean enable) {
        if (enable) {
            mHandler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    if (Build.VERSION.SDK_INT < 21) {
                        bluetoothAdapter.stopLeScan(mLeScanCallback);
                    } else {
                        mLEScanner.stopScan(mScanCallback);

                    }
                }
            }, SCAN_PERIOD);
            if (Build.VERSION.SDK_INT < 21) {
                bluetoothAdapter.startLeScan(mLeScanCallback);
            } else {
                mLEScanner.startScan(filters, settings, mScanCallback);
            }
        } else {
            if (Build.VERSION.SDK_INT < 21) {
                bluetoothAdapter.stopLeScan(mLeScanCallback);
            } else {
                mLEScanner.stopScan(mScanCallback);
            }
        }
    }

    private String SERVICE_UUID_STR = "19B10000-E8F2-537E-4F6C-D104768A1214";

    private UUID LEFT_RIGHT_UUID =  UUID.fromString("19B10001-E8F2-537E-4F6C-D104768A1214");
    private UUID SPEED_UUID =  UUID.fromString("19B10001-E8F2-537E-4F6C-D104768A1215");
    private UUID LRS_UUID =  UUID.fromString("19B10001-E8F2-537E-4F6C-D104768A1216");

    private ScanCallback mScanCallback = new ScanCallback() {
        @Override
        public void onScanResult(int callbackType, ScanResult result) {
            Log.i("callbackType", String.valueOf(callbackType));
            Log.i("result", result.toString());
            try {
                if (result.getScanRecord().getServiceUuids().get(0).getUuid().toString().toUpperCase().equals(SERVICE_UUID_STR)) {
                    BluetoothDevice btDevice = result.getDevice();
                    connectToDevice(btDevice);
                }
            }
            catch (Exception e) { }
        }

        @Override
        public void onBatchScanResults(List<ScanResult> results) {
            for (ScanResult sr : results) {
                Log.i("ScanResult - Results", sr.toString());
            }
        }

        @Override
        public void onScanFailed(int errorCode) {
            Log.e("Scan Failed", "Error Code: " + errorCode);
        }
    };

    private BluetoothAdapter.LeScanCallback mLeScanCallback =
            new BluetoothAdapter.LeScanCallback() {
                @Override
                public void onLeScan(final BluetoothDevice device, int rssi,
                                     byte[] scanRecord) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            Log.i("onLeScan", device.toString());
                            connectToDevice(device);
                        }
                    });
                }
            };

    public void connectToDevice(BluetoothDevice device) {
        if (mGatt == null) {
            mGatt = device.connectGatt(this, false, gattCallback);
            scanLeDevice(false);// will stop after first device detection
        }
    }

    private final BluetoothGattCallback gattCallback = new BluetoothGattCallback() {
        @Override
        public void onConnectionStateChange(BluetoothGatt gatt, int status, int newState) {
            Log.i("onConnectionStateChange", "Status: " + status);
            switch (newState) {
                case BluetoothProfile.STATE_CONNECTED:
                    Log.i("gattCallback", "STATE_CONNECTED");
                    MainActivity.this.status = ConnectionStatus.DISCOVERING;
                    gatt.discoverServices();
                    break;
                case BluetoothProfile.STATE_DISCONNECTED:
                    Log.e("gattCallback", "STATE_DISCONNECTED");
                    app().stopServiceThread();
                    gatt.discoverServices();
                    MainActivity.this.status = ConnectionStatus.DISCONNECTED;
                    break;
                default:
                    Log.e("gattCallback", "STATE_OTHER");
            }

        }

        @Override
        public void onServicesDiscovered(BluetoothGatt gatt, int status) {
            List<BluetoothGattService> services = gatt.getServices();
            Log.i("onServicesDiscovered", services.toString());
            if (!services.isEmpty()) {
                for (BluetoothGattService s : services) {
                    if (s.getUuid().toString().toUpperCase().equals(SERVICE_UUID_STR)) {
                        BluetoothGattCharacteristic lrChar = s.getCharacteristic(LEFT_RIGHT_UUID);
                        BluetoothGattCharacteristic speedChar = s.getCharacteristic(SPEED_UUID);
                        BluetoothGattCharacteristic lrsChar = s.getCharacteristic(LRS_UUID);
                        app().startServiceThread(gatt, lrChar, speedChar, lrsChar);
                        MainActivity.this.status = ConnectionStatus.CONNECTED_OK;
                    }
                }
            }

        }

        @Override
        public void onCharacteristicRead(BluetoothGatt gatt,
                                         BluetoothGattCharacteristic
                                                 characteristic, int status) {

        }


        @Override
        public void onCharacteristicChanged(BluetoothGatt gatt, BluetoothGattCharacteristic characteristic) {
            Log.i("onCharacteristicChgVal", String.valueOf(characteristic.getValue()[0]));
        }

    };
	static boolean FILTER = false;
	static boolean SMOOTH = true;
	
	final static int SMOOTH_SZ = 12;
	float XVALS[] = new float[SMOOTH_SZ];
	float YVALS[] = new float[SMOOTH_SZ];
	float smoothX;
	float smoothY;
	int smoothCnt=0;
	
	@Override
	public void onSensorChanged(SensorEvent event) {
		float a;
		float y;
		
		// Filter the values.
		if (FILTER) {
			onAccelerometerChanged(event.values[0], event.values[1], event.values[2]);
			// Normalize the value to a short
			y = accelFilter[1];
			
		}
		else if (SMOOTH) {
			smoothEm(event.values[0], event.values[1]);
			y = smoothY;
		}
		else {
			y =event.values[1];
		}
		
		
		
//		Log.d(TAG, "" + event.values[1] + "->" + y);
		
		// LEFT/RIGHT
		y = y / 10.0f; // This appears to be close to the max turn rato.
		
		leftRight = (short) (y * Short.MAX_VALUE);
		rValueTextView.setText(Short.toString(leftRight));
		
		
		
		// SPEED
		// Normalize the value to a short, limit to range and reverse.
		// 1. Normalize to limit of 10, gives range 0 - 1.
		// 2. reverse the value: higher values become lower values
		// 3. cut out low range 0.25 and lower.
		
//		x = x / 10.0f;
//		x = (1.0f - x)-0.25f;
//		speed = (short) (x * Short.MAX_VALUE);
		int val = acceleratorBar.getProgress();
		if (val < 0) val = 0;
		else if (val > Short.MAX_VALUE) val = (int)Short.MAX_VALUE;
		speed = (short)val;
		aValueTextView.setText(Short.toString(speed));
		
		getRKApp().updateSpeedDirection(speed, leftRight);
	}

	private void smoothEm(float x, float y) {
		XVALS[smoothCnt] = x;
		YVALS[smoothCnt] = y;
		smoothCnt++;
		if (smoothCnt >= SMOOTH_SZ) smoothCnt=0;
		double sx=0.0f, sy=0.0f;
		for (int i=0; i < SMOOTH_SZ; i++) {
			sx += XVALS[i];
			sy += YVALS[i];
		}
		smoothX = (float)(sx/SMOOTH_SZ);
		smoothY = (float)(sy/SMOOTH_SZ);
	}

	protected double norm(double x, double y, double z) {
		return Math.sqrt((x*x)+(y*y)+(z*z));
	}
	
	protected float clamp(float c, float min, float max) {
		if (c < min) return min;
		if (c > max) return max;
		return c;
	}
	
	private static final boolean ADAPTIVE_ACCEL_FILTER = true;
	float lastAccel[] = new float[3];
	float accelFilter[] = new float[3];

	public void onAccelerometerChanged(float accelX, float accelY, float accelZ) {
	    // high pass filter
	    float updateFreq = 10; // match this to your update speed
	    float cutOffFreq = 0.9f;
	    float RC = 1.0f / cutOffFreq;
	    float dt = 1.0f / updateFreq;
	    float filterConstant = RC / (dt + RC);
	    float alpha = filterConstant; 
	    float kAccelerometerMinStep = 0.033f;
	    float kAccelerometerNoiseAttenuation = 3.0f;

	    if(ADAPTIVE_ACCEL_FILTER)
	    {
	        float d = clamp((float)(Math.abs(norm(accelFilter[0], accelFilter[1], accelFilter[2]) - norm(accelX, accelY, accelZ)) / kAccelerometerMinStep - 1.0f), 0.0f, 1.0f);
	        alpha = d * filterConstant / kAccelerometerNoiseAttenuation + (1.0f - d) * filterConstant;
	    }

	    accelFilter[0] = (float) (alpha * (accelFilter[0] + accelX - lastAccel[0]));
	    accelFilter[1] = (float) (alpha * (accelFilter[1] + accelY - lastAccel[1]));
	    accelFilter[2] = (float) (alpha * (accelFilter[2] + accelZ - lastAccel[2]));

	    lastAccel[0] = accelX;
	    lastAccel[1] = accelY;
	    lastAccel[2] = accelZ;
	}
}
