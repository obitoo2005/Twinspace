package dev.twinspace.sample;
public class Home extends android.app.Activity {
    @Override protected void onCreate(android.os.Bundle state) {
        super.onCreate(state);
        android.widget.TextView label = new android.widget.TextView(this);
        label.setText(getPackageName());
        setContentView(label);
    }
}
