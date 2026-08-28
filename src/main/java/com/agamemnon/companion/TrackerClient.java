package com.agamemnon.companion;

import com.google.gson.Gson;
import java.io.IOException;
import java.util.function.Consumer;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.extern.slf4j.Slf4j;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.HttpUrl;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/**
 * Sends payloads to the tracker API.
 *
 * The OkHttp client and Gson instance are the ones RuneLite provides, and every
 * call goes out through {@code enqueue} — nothing here blocks, and nothing here
 * runs on the client thread.
 */
@Slf4j
@Singleton
class TrackerClient
{
	/** Named in the config description so the user can see where data goes. */
	static final String SERVICE_HOST = "companion.tpbrothers.com.br";

	private static final String DEFAULT_BASE_URL = "https://" + SERVICE_HOST + "/api/v1";

	/**
	 * Lets a development client point at a local API without exposing an
	 * editable URL field in the config. A free-text URL setting is a generic
	 * exfiltration channel and a strong reason for Plugin Hub rejection.
	 */
	private static final String BASE_URL_PROPERTY = "agamemnon.baseUrl";

	private static final MediaType JSON = MediaType.parse("application/json");

	private final OkHttpClient okHttpClient;
	private final Gson gson;

	@Inject
	TrackerClient(OkHttpClient okHttpClient, Gson gson)
	{
		this.okHttpClient = okHttpClient;
		this.gson = gson;
	}

	static String baseUrl()
	{
		return System.getProperty(BASE_URL_PROPERTY, DEFAULT_BASE_URL);
	}

	void submitXp(String token, XpSyncPayload payload, Consumer<SyncOutcome> onOutcome)
	{
		submit("/sync", token, payload, onOutcome);
	}

	void submitSlayer(String token, SlayerSyncPayload payload, Consumer<SyncOutcome> onOutcome)
	{
		submit("/slayer", token, payload, onOutcome);
	}

	void submitFarming(String token, FarmingSyncPayload payload, Consumer<SyncOutcome> onOutcome)
	{
		submit("/farming", token, payload, onOutcome);
	}

	void submitAchievements(
		String token, AchievementSyncPayload payload, Consumer<SyncOutcome> onOutcome)
	{
		submit("/achievements", token, payload, onOutcome);
	}

	void submitQuestCatalog(
		String token, QuestCatalogSyncPayload payload, Consumer<SyncOutcome> onOutcome)
	{
		submit("/quest-catalog", token, payload, onOutcome);
	}

	private void submit(String path, String token, Object payload, Consumer<SyncOutcome> onOutcome)
	{
		HttpUrl url = HttpUrl.parse(baseUrl() + path);
		if (url == null)
		{
			log.debug("tracker base URL is not a valid HTTP URL");
			onOutcome.accept(SyncOutcome.TRANSIENT_FAILURE);
			return;
		}

		Request request = new Request.Builder()
			.url(url)
			.header("Authorization", "Bearer " + token)
			.post(RequestBody.create(JSON, gson.toJson(payload)))
			.build();

		okHttpClient.newCall(request).enqueue(new Callback()
		{
			@Override
			public void onFailure(Call call, IOException e)
			{
				// Debug, not info: this fires on every hiccup and the message
				// can carry the request URL.
				log.debug("tracker request to {} failed", path, e);
				onOutcome.accept(SyncOutcome.TRANSIENT_FAILURE);
			}

			@Override
			public void onResponse(Call call, Response response)
			{
				// Closing the Response closes its body, which OkHttp requires
				// even when the body is never read.
				try (Response ignored = response)
				{
					onOutcome.accept(classify(response.code()));
				}
			}
		});
	}

	private static SyncOutcome classify(int code)
	{
		if (code >= 200 && code < 300)
		{
			return SyncOutcome.SUCCESS;
		}

		if (code == 401 || code == 403)
		{
			return SyncOutcome.AUTH_REJECTED;
		}

		log.debug("tracker request rejected with status {}", code);
		return SyncOutcome.TRANSIENT_FAILURE;
	}
}
