package local.automation.board;
import android.app.Activity;
import android.os.Bundle;
import android.widget.*;
public class Board extends Activity {
  int count=0;
  public void onCreate(Bundle state) {
    super.onCreate(state);
    ScrollView page=new ScrollView(this);
    LinearLayout body=new LinearLayout(this);
    body.setPadding(24,48,24,48);
    body.setOrientation(LinearLayout.VERTICAL);
    TextView status=new TextView(this);
    status.setText("Count 0");
    status.setTextSize(28);
    body.addView(status);
    Button go=new Button(this);
    go.setText("Coffee");
    go.setOnClickListener(v->status.setText("Count "+ (++count)));
    body.addView(go);
    EditText box=new EditText(this);
    box.setHint("Search");
    body.addView(box);
    Button send=new Button(this);
    send.setText("Send");
    send.setOnClickListener(v->status.setText("Sent"));
    body.addView(send);
    for (int i=1;i<=45;i++){
      TextView item=new TextView(this);
      item.setText("Shop "+i);
      item.setTextSize(23);
      item.setPadding(24,45,24,45);
      body.addView(item);
    }
    page.addView(body);
    setContentView(page);
  }
}
