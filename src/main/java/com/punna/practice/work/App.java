package com.punna.practice.work;

import com.google.gson.*;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class App {

	private static final Pattern INDEXED_TOKEN = Pattern.compile("^([a-zA-Z_][a-zA-Z0-9_]*)\\[(\\d+|\\*)]$");

	private final Gson gson = new GsonBuilder().setPrettyPrinting().create();

	public JsonElement get(String path, JsonElement root) {
		return get(path.split("\\."), 0, root);
	}

	private JsonElement get(String[] tokens, int idx, JsonElement current) {
		if (idx == tokens.length)
			return current;

		String token = tokens[idx];
		Matcher matcher = INDEXED_TOKEN.matcher(token);

		if (!current.isJsonObject())
			throw new IllegalArgumentException("Expected object before: " + token);

		JsonObject obj = current.getAsJsonObject();

		if (matcher.matches()) {
			String name = matcher.group(1);
			String raw = matcher.group(2);
			JsonArray arr = obj.getAsJsonArray(name);

			if (raw.equals("*"))
				throw new IllegalArgumentException("Wildcard not supported in get()");

			int index = Integer.parseInt(raw);
			return get(tokens, idx + 1, arr.get(index));
		}

		return get(tokens, idx + 1, obj.get(token));
	}

	public void update(String path, JsonElement root, Function<JsonElement, JsonElement> mapper) {
		update(path.split("\\."), 0, root, mapper);
	}

	private void update(String[] tokens, int idx, JsonElement current, Function<JsonElement, JsonElement> mapper) {

		String token = tokens[idx];
		Matcher matcher = INDEXED_TOKEN.matcher(token);

		if (idx == tokens.length - 1) {
			applyWildcardMutation(current, token, matcher, mapper);
			return;
		}

		descendWildcard(current, token, matcher, tokens, idx, mapper);
	}

	private void descendWildcard(JsonElement current, String token, Matcher matcher, String[] tokens, int idx,
			Function<JsonElement, JsonElement> mapper) {

		if (!current.isJsonObject())
			throw new IllegalArgumentException("Expected object before: " + token);

		JsonObject obj = current.getAsJsonObject();

		if (!matcher.matches()) {
			update(tokens, idx + 1, obj.get(token), mapper);
			return;
		}

		String name = matcher.group(1);
		String raw = matcher.group(2);
		JsonArray arr = obj.getAsJsonArray(name);

		if (raw.equals("*")) {
			for (JsonElement e : arr) {
				update(tokens, idx + 1, e, mapper);
			}
		}
		else {
			int index = Integer.parseInt(raw);
			update(tokens, idx + 1, arr.get(index), mapper);
		}
	}

	private void applyWildcardMutation(JsonElement parent, String token, Matcher matcher,
			Function<JsonElement, JsonElement> mapper) {

		if (!parent.isJsonObject())
			throw new IllegalArgumentException("Expected object before: " + token);

		JsonObject obj = parent.getAsJsonObject();

		if (!matcher.matches()) {
			obj.add(token, mapper.apply(obj.get(token)));
			return;
		}

		String name = matcher.group(1);
		String raw = matcher.group(2);
		JsonArray arr = obj.getAsJsonArray(name);

		if (raw.equals("*")) {
			for (int i = 0; i < arr.size(); i++) {
				arr.set(i, mapper.apply(arr.get(i)));
			}
		}
		else {
			int index = Integer.parseInt(raw);
			arr.set(index, mapper.apply(arr.get(index)));
		}
	}

	public static void main(String[] args) {
		App engine = new App();

		String json = """
				{
				  "user": {
				    "profile": {
				      "name": "Pavan",
				      "contact": {
				        "emails": ["a@x.com", "b@y.com"],
				        "phones": [
				          { "type": "home", "number": "111-111" },
				          { "type": "office", "number": "222-222" }
				        ]
				      }
				    }
				  },
				  "accounts": [
				    {
				      "type": "salary",
				      "bank": "HDFC",
				      "transactions": [
				        { "id": "TX1", "amount": 1000, "tags": ["food"] },
				        { "id": "TX2", "amount": 2000, "tags": ["rent"] }
				      ]
				    },
				    {
				      "type": "savings",
				      "bank": "ICICI",
				      "transactions": [
				        { "id": "TX3", "amount": 3000, "tags": ["investment"] }
				      ]
				    }
				  ],
				  "settings": {
				    "devices": [
				      { "name": "iPhone", "os": "iOS" },
				      { "name": "Pixel", "os": "Android" }
				    ]
				  }
				}
				""";

		JsonObject root = new GsonBuilder().setPrettyPrinting().create().fromJson(json, JsonObject.class);

		// Case 1
		engine.update("user.profile.name", root, old -> new JsonPrimitive(old.getAsString().toUpperCase()));

		// Case 2
		engine.update("user.profile.contact.phones[*].number", root, old -> new JsonPrimitive("XXX-XXX"));

		// Case 3
		engine.update("accounts[*].transactions[*].amount", root, old -> new JsonPrimitive(old.getAsInt() + 500));

		// Case 4
		engine.update("accounts[0].transactions[*].tags", root, old -> {
			JsonArray arr = old.getAsJsonArray();
			arr.add("VIP");
			return arr;
		});

		// Case 5
		engine.update("settings.devices[*].name", root, old -> new JsonPrimitive("MY-" + old.getAsString()));

		// Case 6
		engine.update("user.profile.contact.emails[*]", root,
				old -> new JsonPrimitive(old.getAsString().toUpperCase()));

		String s = """
				{
				  "user": {
				    "profile": {
				      "name": "PAVAN",
				      "contact": {
				        "emails": [
				          "A@X.COM",
				          "B@Y.COM"
				        ],
				        "phones": [
				          {
				            "type": "home",
				            "number": "XXX-XXX"
				          },
				          {
				            "type": "office",
				            "number": "XXX-XXX"
				          }
				        ]
				      }
				    }
				  },
				  "accounts": [
				    {
				      "type": "salary",
				      "bank": "HDFC",
				      "transactions": [
				        {
				          "id": "TX1",
				          "amount": 1500,
				          "tags": [
				            "food",
				            "VIP"
				          ]
				        },
				        {
				          "id": "TX2",
				          "amount": 2500,
				          "tags": [
				            "rent",
				            "VIP"
				          ]
				        }
				      ]
				    },
				    {
				      "type": "savings",
				      "bank": "ICICI",
				      "transactions": [
				        {
				          "id": "TX3",
				          "amount": 3500,
				          "tags": [
				            "investment"
				          ]
				        }
				      ]
				    }
				  ],
				  "settings": {
				    "devices": [
				      {
				        "name": "MY-iPhone",
				        "os": "iOS"
				      },
				      {
				        "name": "MY-Pixel",
				        "os": "Android"
				      }
				    ]
				  }
				}
				""";
		System.out.println(root.toString());
	}

}
