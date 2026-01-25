package org.springframework.web.filter;

import com.google.common.hash.HashCode;
import com.google.common.hash.Hashing;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.util.ContentCachingResponseWrapper;
import org.springframework.web.util.WebUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Custom implementation of ETag filter that uses SHA-512 for generating ETags.
 * This is a standalone implementation that doesn't rely on Spring's ShallowEtagHeaderFilter.
 */
public class Sha512ShallowEtagHeaderFilter extends OncePerRequestFilter {

    private static final String HEADER_ETAG = "ETag";
    private static final String HEADER_IF_NONE_MATCH = "If-None-Match";
    private static final String HEADER_CACHE_CONTROL = "Cache-Control";
    private static final int HTTP_NOT_MODIFIED = 304;

	@Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        
        HttpServletResponse responseToUse = response;
        
        if (!isAsyncDispatch(request) && !(response instanceof ContentCachingResponseWrapper)) {
            responseToUse = new ContentCachingResponseWrapper(response);
        }
        
        String requestETag = request.getHeader(HEADER_IF_NONE_MATCH);
        
        filterChain.doFilter(request, responseToUse);
        
        if (!isAsyncStarted(request)) {
            updateResponse(request, responseToUse, requestETag);
        }
    }
    
    private void updateResponse(HttpServletRequest request, HttpServletResponse response, String requestETag) 
            throws IOException {
        
        ContentCachingResponseWrapper wrapper = WebUtils.getNativeResponse(response, ContentCachingResponseWrapper.class);
        if (wrapper == null) {
            return;
        }
        
        byte[] body = wrapper.getContentAsByteArray();
        if (body.length > 0) {
            String eTag = generateETagHeaderValue(body);
            response.setHeader(HEADER_ETAG, eTag);
            
            if (eTag.equals(requestETag)) {
                response.setStatus(HTTP_NOT_MODIFIED);
                response.setHeader(HEADER_CACHE_CONTROL, "no-transform");
                response.setContentLength(0);
                return;
            }
        }
        
        wrapper.copyBodyToResponse();
    }
    
    protected String generateETagHeaderValue(byte[] body) {
        final HashCode hash = Hashing.sha512().hashBytes(body);
		return "\"" + hash + "\"";
	}
}
