import asyncio
import aiohttp
import time

URL = "http://localhost:8080/api/submissions"

# A minimal valid submission request
payload = {
    "studentId": 1,
    "examId": 1,
    "problemId": 1,
    "language": "java",
    "code": "public class Main { public static void main(String[] args) { System.out.println(\"Hello\"); } }",
    "autosubmit": True
}

async def make_request(session, idx, student_id):
    start = time.time()
    try:
        req_payload = payload.copy()
        req_payload["studentId"] = student_id
        
        async with session.post(URL, json=req_payload) as response:
            status = response.status
            text = await response.text()
            end = time.time()
            print(f"Request {idx} (student {student_id}) finished in {end-start:.2f}s with status {status}: {text[:50]}")
            return status
    except Exception as e:
        end = time.time()
        print(f"Request {idx} failed in {end-start:.2f}s: {str(e)}")
        return 0

async def main():
    print("Starting load test: blasting 60 submissions for student 1...")
    # Using 60 same student IDs to hit the 1-per-5-sec rate limit
    async with aiohttp.ClientSession() as session:
        tasks = [make_request(session, i, 1) for i in range(60)]
        results = await asyncio.gather(*tasks)
        
        status_counts = {}
        for r in results:
            status_counts[r] = status_counts.get(r, 0) + 1
            
        print("\nSummary of HTTP Status Codes:")
        for status, count in status_counts.items():
            print(f"{status}: {count}")

if __name__ == "__main__":
    asyncio.run(main())
